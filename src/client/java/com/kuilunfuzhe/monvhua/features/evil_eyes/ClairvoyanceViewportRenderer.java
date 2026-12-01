package com.kuilunfuzhe.monvhua.features.evil_eyes;

import com.kuilunfuzhe.monvhua.compat.DhCompat;
import com.kuilunfuzhe.monvhua.compat.IrisMirrorCompat;
import com.kuilunfuzhe.monvhua.features.mirror.FramebufferOverride;
import com.kuilunfuzhe.monvhua.features.mirror.MirrorFramebufferCompositor;
import com.kuilunfuzhe.monvhua.mixin.CameraAccessor;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class ClairvoyanceViewportRenderer {
	private static final AtomicBoolean renderingPreview = new AtomicBoolean(false);
	private static final double CAMERA_DISTANCE = 4.0;
	private static final int MAX_TARGETS = 6;
	private static final int SINGLE_SLOT = MAX_TARGETS;
	private static final int SLOT_COUNT = MAX_TARGETS + 1;
	private static final long IDLE_RENDER_INTERVAL_TICKS = 40L;
	private static final int[] INITIAL_LOAD_ORDER = new int[]{0, 1, 2, 3, 4, 5};

	private static final UUID[] selectedTargets = new UUID[SLOT_COUNT];
	private static final TextureTarget[] previewFramebuffers = new TextureTarget[SLOT_COUNT];
	private static final Float[] smoothYaws = new Float[SLOT_COUNT];
	private static final Double[] smoothDistances = new Double[SLOT_COUNT];
	private static final Vec3[] smoothCameraPositions = new Vec3[SLOT_COUNT];
	private static final long[] lastPreviewRenderTicks = new long[SLOT_COUNT];
	private static final boolean[] firstFrameRendered = new boolean[SLOT_COUNT];
	private static int hoveredSlot = -1;
	private static int expandedSlot = -1;

	private ClairvoyanceViewportRenderer() {
	}

	public static void setSelectedTarget(UUID target) {
		if (target == null) {
			clearSlot(0);
			return;
		}
		if (!target.equals(selectedTargets[0])) {
			removeTarget(target);
			shiftRightFrom(0);
			selectedTargets[0] = target;
			resetSmoothing(0);
		}
	}

	public static UUID getSelectedTarget() {
		return selectedTargets[0];
	}

	public static void setSingleSelectedTarget(UUID target) {
		if (target == null) {
			clearSlot(SINGLE_SLOT);
			return;
		}
		if (!target.equals(selectedTargets[SINGLE_SLOT])) {
			selectedTargets[SINGLE_SLOT] = target;
			lastPreviewRenderTicks[SINGLE_SLOT] = 0L;
			firstFrameRendered[SINGLE_SLOT] = false;
			resetSmoothing(SINGLE_SLOT);
		}
	}

	public static UUID getSingleSelectedTarget() {
		return selectedTargets[SINGLE_SLOT];
	}

	public static boolean hasSingleSelectedTarget() {
		return selectedTargets[SINGLE_SLOT] != null;
	}

	public static void clearSelectedTarget(UUID target) {
		if (target == null) {
			clearAllTargets();
			clearSlot(SINGLE_SLOT);
			return;
		}
		for (int i = 0; i < MAX_TARGETS; i++) {
			if (target.equals(selectedTargets[i])) {
				clearSlot(i);
			}
		}
		if (target.equals(selectedTargets[SINGLE_SLOT])) {
			clearSlot(SINGLE_SLOT);
		}
		compactTargets();
	}

	public static void syncPreviewTargets(Collection<UUID> candidates) {
		if (candidates == null || candidates.isEmpty()) {
			clearAllTargets();
			return;
		}
		for (int i = 0; i < MAX_TARGETS; i++) {
			UUID target = selectedTargets[i];
			if (target != null && !candidates.contains(target)) {
				clearSlot(i);
			}
		}
		compactTargets();
		for (UUID candidate : candidates) {
			if (candidate == null || containsTarget(candidate)) {
				continue;
			}
			int slot = firstEmptySlot();
			if (slot < 0) {
				break;
			}
			selectedTargets[slot] = candidate;
			resetSmoothing(slot);
		}
	}

	public static boolean hasPreviewTarget() {
		for (UUID target : selectedTargets) {
			if (target != null) return true;
		}
		return false;
	}

	public static int previewTargetCount() {
		int count = 0;
		for (UUID target : selectedTargets) {
			if (target != null) count++;
		}
		return count;
	}

	public static boolean hasTargetAtSlot(int slot) {
		return slot >= 0 && slot < MAX_TARGETS && selectedTargets[slot] != null;
	}

	public static void setInteractiveSlots(int hovered, int expanded) {
		hoveredSlot = hovered >= 0 && hovered < MAX_TARGETS ? hovered : -1;
		expandedSlot = expanded >= 0 && expanded < MAX_TARGETS ? expanded : -1;
	}

	public static boolean shouldRenderPreviewWorld() {
		Minecraft client = Minecraft.getInstance();
		return Evil_EyesClient.isViewportMode()
			&& client.screen instanceof com.kuilunfuzhe.monvhua.gui.evil_eyes.Evil_eyesScreen
			&& (Evil_EyesClient.isSingleSelectedMode() ? hasSingleSelectedTarget() : hasPreviewTarget());
	}

	public static void renderPreviewWorld(DeltaTracker tickCounter, GpuBufferSlice fog, Vector4f fogColor, Camera mainCamera, Matrix4f positionMatrix, Matrix4f projectionMatrix) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.player == null) return;
		if (Evil_EyesClient.isSingleSelectedMode()) {
			renderSinglePreviewWorld(client, tickCounter, fog, fogColor, mainCamera, positionMatrix, projectionMatrix);
			return;
		}
		if (!hasPreviewTarget()) return;
		if (renderingPreview.getAndSet(true)) return;

		try {
			int initialSlot = firstInitialLoadSlot();
			for (int slot = 0; slot < MAX_TARGETS; slot++) {
				UUID targetId = selectedTargets[slot];
				if (targetId == null) continue;
				if (!shouldRenderSlot(client, slot, initialSlot)) continue;
				Entity target = client.level.getEntity(targetId);
				if (target == null || !target.isAlive()) {
					clearSlot(slot);
					continue;
				}
				renderPreviewSlot(slot, client, target, tickCounter, fog, fogColor, mainCamera, positionMatrix, projectionMatrix);
				lastPreviewRenderTicks[slot] = client.level.getGameTime();
				firstFrameRendered[slot] = true;
			}
			compactTargets();
		} finally {
			renderingPreview.set(false);
		}
	}

	private static void renderSinglePreviewWorld(Minecraft client, DeltaTracker tickCounter, GpuBufferSlice fog, Vector4f fogColor, Camera mainCamera, Matrix4f positionMatrix, Matrix4f projectionMatrix) {
		UUID targetId = selectedTargets[SINGLE_SLOT];
		if (targetId == null) return;
		if (renderingPreview.getAndSet(true)) return;

		try {
			Entity target = client.level.getEntity(targetId);
			if (target == null || !target.isAlive()) {
				clearSlot(SINGLE_SLOT);
				return;
			}
			renderPreviewSlot(SINGLE_SLOT, client, target, tickCounter, fog, fogColor, mainCamera, positionMatrix, projectionMatrix);
			lastPreviewRenderTicks[SINGLE_SLOT] = client.level.getGameTime();
			firstFrameRendered[SINGLE_SLOT] = true;
		} finally {
			renderingPreview.set(false);
		}
	}

	private static boolean shouldRenderSlot(Minecraft client, int slot, int initialSlot) {
		if (slot == hoveredSlot || slot == expandedSlot) {
			return true;
		}
		if (slot == initialSlot) {
			return true;
		}
		if (!firstFrameRendered[slot]) {
			return false;
		}
		long now = client.level.getGameTime();
		if (previewFramebuffers[slot] == null && lastPreviewRenderTicks[slot] == 0L) {
			lastPreviewRenderTicks[slot] = now - IDLE_RENDER_INTERVAL_TICKS + slot * Math.max(1L, IDLE_RENDER_INTERVAL_TICKS / MAX_TARGETS);
		}
		return now - lastPreviewRenderTicks[slot] >= IDLE_RENDER_INTERVAL_TICKS;
	}

	private static int firstInitialLoadSlot() {
		for (int slot : INITIAL_LOAD_ORDER) {
			if (slot >= 0 && slot < MAX_TARGETS && selectedTargets[slot] != null && !firstFrameRendered[slot]) {
				return slot;
			}
		}
		for (int slot = 0; slot < MAX_TARGETS; slot++) {
			if (selectedTargets[slot] != null && !firstFrameRendered[slot]) {
				return slot;
			}
		}
		return -1;
	}

	private static void renderPreviewSlot(int slot, Minecraft client, Entity target, DeltaTracker tickCounter, GpuBufferSlice fog, Vector4f fogColor, Camera mainCamera, Matrix4f positionMatrix, Matrix4f projectionMatrix) {
		int fbw = client.getMainRenderTarget().width;
		int fbh = client.getMainRenderTarget().height;
		if (fbw <= 0 || fbh <= 0) return;
		previewFramebuffers[slot] = resizeFbo(previewFramebuffers[slot], "clairvoyance_preview_" + slot, fbw, fbh);
		TextureTarget previewFramebuffer = previewFramebuffers[slot];

		ViewPose pose = computeViewPose(slot, client, target);
		RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
			previewFramebuffer.getColorTexture(),
			0xFF000000,
			previewFramebuffer.getDepthTexture(),
			1.0
		);

		GpuTextureView previousColorOutput = RenderSystem.outputColorTextureOverride;
		GpuTextureView previousDepthOutput = RenderSystem.outputDepthTextureOverride;
		GpuBufferSlice previousFog = RenderSystem.getShaderFog();
		RenderSystem.backupProjectionMatrix();
		DhCompat.suspend();
		IrisMirrorCompat.beginMirrorRender();
		FramebufferOverride.setOverride(previewFramebuffer);
		RenderSystem.outputColorTextureOverride = previewFramebuffer.getColorTextureView();
		RenderSystem.outputDepthTextureOverride = previewFramebuffer.getDepthTextureView();
		try {
			Camera camera = new Camera();
			camera.setup(client.level, client.player, false, false, tickCounter.getGameTimeDeltaPartialTick(false));
			CameraAccessor accessor = (CameraAccessor) camera;
			accessor.invokeSetPos(pose.pos.x, pose.pos.y, pose.pos.z);
			accessor.invokeSetRotation(pose.yaw, pose.pitch);

			Quaternionf rotation = camera.rotation().conjugate(new Quaternionf());
			Matrix4f view = new Matrix4f().rotation(rotation);
			Matrix4f projection = new Matrix4f(projectionMatrix);
			client.levelRenderer.prepareCullFrustum(pose.pos, view, projection);
			client.levelRenderer.renderLevel(
				GraphicsResourceAllocator.UNPOOLED, tickCounter, false,
				camera, view, projection, fog, fogColor, true
			);
		} finally {
			client.levelRenderer.prepareCullFrustum(mainCamera.getPosition(), new Matrix4f(positionMatrix), new Matrix4f(projectionMatrix));
			RenderSystem.restoreProjectionMatrix();
			RenderSystem.setShaderFog(previousFog);
			RenderSystem.outputColorTextureOverride = previousColorOutput;
			RenderSystem.outputDepthTextureOverride = previousDepthOutput;
			FramebufferOverride.clearOverride();
			IrisMirrorCompat.endMirrorRender();
			DhCompat.resume();
		}
	}

	public static void renderPreviewRect(GuiGraphics context, int x, int y, int width, int height) {
		renderPreviewRect(context, 0, x, y, width, height);
	}

	public static void renderPreviewRect(GuiGraphics context, int slot, int x, int y, int width, int height) {
		if (slot < 0 || slot >= MAX_TARGETS) return;
		renderPreviewSlotRect(context, slot, x, y, width, height);
	}

	public static void renderSingleSelectedRect(GuiGraphics context, int x, int y, int width, int height) {
		renderPreviewSlotRect(context, SINGLE_SLOT, x, y, width, height);
	}

	private static void renderPreviewSlotRect(GuiGraphics context, int slot, int x, int y, int width, int height) {
		if (slot < 0 || slot >= SLOT_COUNT) return;
		TextureTarget previewFramebuffer = previewFramebuffers[slot];
		if (selectedTargets[slot] == null) return;
		Minecraft client = Minecraft.getInstance();
		if (previewFramebuffer == null) {
			renderLoadingRect(context, client, x, y, width, height);
			return;
		}
		var mainFramebuffer = client.getMainRenderTarget();
		if (previewFramebuffer.width != mainFramebuffer.width || previewFramebuffer.height != mainFramebuffer.height) {
			renderLoadingRect(context, client, x, y, width, height);
			return;
		}
		MirrorFramebufferCompositor.renderGuiRect(context, previewFramebuffer, x, y, width, height);
	}

	private static void renderLoadingRect(GuiGraphics context, Minecraft client, int x, int y, int width, int height) {
		context.fill(x, y, x + width, y + height, 0xAA110B1A);
		context.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xAA1E1530);
		context.drawCenteredString(client.font, "Loading...", x + width / 2, y + height / 2 - 4, 0xFF9CA3AF);
	}

	public static void cleanup() {
		for (int i = 0; i < SLOT_COUNT; i++) {
			if (previewFramebuffers[i] != null) {
				previewFramebuffers[i].destroyBuffers();
				previewFramebuffers[i] = null;
			}
			selectedTargets[i] = null;
			lastPreviewRenderTicks[i] = 0L;
			firstFrameRendered[i] = false;
			resetSmoothing(i);
		}
		hoveredSlot = -1;
		expandedSlot = -1;
	}

	private static ViewPose computeViewPose(int slot, Minecraft client, Entity target) {
		float targetYaw = target.getYRot();
		Float smoothYaw = smoothYaws[slot];
		float yaw = smoothYaw == null ? targetYaw : smoothYaw + Mth.wrapDegrees(targetYaw - smoothYaw) * 0.5F;
		smoothYaws[slot] = yaw;

		Vec3 targetPos = target.position();
		Vec3 targetEyePos = target.getEyePosition();
		double radYaw = Math.toRadians(yaw);
		double backX = Math.sin(radYaw);
		double backZ = -Math.cos(radYaw);
		Vec3 idealEnd = targetPos.add(backX * CAMERA_DISTANCE, 1.5, backZ * CAMERA_DISTANCE);

		ClipContext context = new ClipContext(
			targetEyePos, idealEnd,
			ClipContext.Block.COLLIDER,
			ClipContext.Fluid.NONE,
			target
		);
		BlockHitResult hit = client.level.clip(context);
		double rawDistance;
		if (hit.getType() == HitResult.Type.BLOCK) {
			rawDistance = Math.max(0.5, hit.getLocation().distanceTo(targetEyePos) - 0.2);
		} else {
			rawDistance = CAMERA_DISTANCE;
		}
		Double smoothDistance = smoothDistances[slot];
		if (smoothDistance != null) {
			rawDistance = smoothDistance + (rawDistance - smoothDistance) * 0.15;
		}
		double distance = Math.max(0.5, rawDistance);
		smoothDistances[slot] = distance;
		Vec3 rawCameraPos = targetPos.add(backX * distance, 1.5, backZ * distance);
		Vec3 smoothCameraPos = smoothCameraPositions[slot];
		Vec3 cameraPos = smoothCameraPos == null ? rawCameraPos : smoothCameraPos.lerp(rawCameraPos, 0.35);
		smoothCameraPositions[slot] = cameraPos;

		double dx = targetEyePos.x - cameraPos.x;
		double dy = targetEyePos.y - cameraPos.y;
		double dz = targetEyePos.z - cameraPos.z;
		double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
		float cameraYaw = Mth.wrapDegrees((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0F));
		float cameraPitch = Mth.clamp((float) (-Math.toDegrees(Math.atan2(dy, horizontalDistance))), -90.0F, 90.0F);
		return new ViewPose(cameraPos, cameraYaw, cameraPitch);
	}

	private static void resetSmoothing(int slot) {
		smoothYaws[slot] = null;
		smoothDistances[slot] = null;
		smoothCameraPositions[slot] = null;
	}

	private static void clearAllTargets() {
		for (int i = 0; i < MAX_TARGETS; i++) {
			clearSlot(i);
		}
	}

	private static void clearSlot(int slot) {
		selectedTargets[slot] = null;
		lastPreviewRenderTicks[slot] = 0L;
		firstFrameRendered[slot] = false;
		resetSmoothing(slot);
	}

	private static void removeTarget(UUID target) {
		for (int i = 0; i < MAX_TARGETS; i++) {
			if (target.equals(selectedTargets[i])) {
				clearSlot(i);
			}
		}
		compactTargets();
	}

	private static boolean containsTarget(UUID target) {
		for (UUID selectedTarget : selectedTargets) {
			if (target.equals(selectedTarget)) return true;
		}
		return false;
	}

	private static int firstEmptySlot() {
		for (int i = 0; i < MAX_TARGETS; i++) {
			if (selectedTargets[i] == null) return i;
		}
		return -1;
	}

	private static void shiftRightFrom(int index) {
		for (int i = MAX_TARGETS - 1; i > index; i--) {
			selectedTargets[i] = selectedTargets[i - 1];
			smoothYaws[i] = smoothYaws[i - 1];
			smoothDistances[i] = smoothDistances[i - 1];
			smoothCameraPositions[i] = smoothCameraPositions[i - 1];
			lastPreviewRenderTicks[i] = lastPreviewRenderTicks[i - 1];
			firstFrameRendered[i] = firstFrameRendered[i - 1];
		}
		clearSlot(index);
	}

	private static void compactTargets() {
		int write = 0;
		for (int read = 0; read < MAX_TARGETS; read++) {
			if (selectedTargets[read] == null) continue;
			if (write != read) {
				selectedTargets[write] = selectedTargets[read];
				smoothYaws[write] = smoothYaws[read];
				smoothDistances[write] = smoothDistances[read];
				smoothCameraPositions[write] = smoothCameraPositions[read];
				lastPreviewRenderTicks[write] = lastPreviewRenderTicks[read];
				firstFrameRendered[write] = firstFrameRendered[read];
				selectedTargets[read] = null;
				lastPreviewRenderTicks[read] = 0L;
				firstFrameRendered[read] = false;
				resetSmoothing(read);
			}
			write++;
		}
	}

	private static TextureTarget resizeFbo(TextureTarget fbo, String name, int width, int height) {
		if (fbo == null || fbo.width != width || fbo.height != height) {
			if (fbo != null) fbo.destroyBuffers();
			return new TextureTarget(name, width, height, true);
		}
		return fbo;
	}

	private record ViewPose(Vec3 pos, float yaw, float pitch) {
	}
}
