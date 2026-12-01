package com.kuilunfuzhe.monvhua.features.mirror;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.kuilunfuzhe.monvhua.compat.DhCompat;
import com.kuilunfuzhe.monvhua.compat.IrisMirrorCompat;
import com.kuilunfuzhe.monvhua.mixin.CameraAccessor;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;

public class MirrorViewportRenderer {
	private static final AtomicBoolean renderingMirror = new AtomicBoolean(false);
	private static TextureTarget fullMirrorFbo;

	/**
	 * 渲染镜子视角到全屏 FBO（由 WorldRenderer HEAD mixin 调用）
	 */
	public static void renderFullScreenMirror(DeltaTracker tickCounter, GpuBufferSlice fog, Vector4f fogColor, Camera mainCamera, Matrix4f positionMatrix, Matrix4f projectionMatrix) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.player == null) return;
		if (!MirrorClientManager.isActive()) return;
		if (renderingMirror.getAndSet(true)) return;

		try {
			int fbw = client.getMainRenderTarget().width;
			int fbh = client.getMainRenderTarget().height;
			if (fbw <= 0 || fbh <= 0) return;

			fullMirrorFbo = resizeFbo(fullMirrorFbo, "mirror_full", fbw, fbh);

			float yaw = mainCamera.getYRot();
			float pitch = mainCamera.getXRot();
			Vec3 pos = MirrorClientManager.getActiveSlotCameraPos(mainCamera.getPosition());
			if (pos == null) return;

			RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
				fullMirrorFbo.getColorTexture(),
				0xFF000000,
				fullMirrorFbo.getDepthTexture(),
				1.0
			);

			GpuTextureView previousColorOutput = RenderSystem.outputColorTextureOverride;
			GpuTextureView previousDepthOutput = RenderSystem.outputDepthTextureOverride;
			GpuBufferSlice previousFog = RenderSystem.getShaderFog();
			RenderSystem.backupProjectionMatrix();
			DhCompat.suspend();
			IrisMirrorCompat.beginMirrorRender();
			FramebufferOverride.setOverride(fullMirrorFbo);
			RenderSystem.outputColorTextureOverride = fullMirrorFbo.getColorTextureView();
			RenderSystem.outputDepthTextureOverride = fullMirrorFbo.getDepthTextureView();
			try {
				Camera cam = new Camera();
				cam.setup(client.level, client.player, false, false, tickCounter.getGameTimeDeltaPartialTick(false));
				CameraAccessor acc = (CameraAccessor) cam;
				acc.invokeSetPos(pos.x, pos.y, pos.z);
				acc.invokeSetRotation(yaw, pitch);

				Matrix4f view = new Matrix4f(positionMatrix);
				Matrix4f projection = new Matrix4f(projectionMatrix);

				client.levelRenderer.prepareCullFrustum(pos, view, projection);
				client.levelRenderer.renderLevel(
					GraphicsResourceAllocator.UNPOOLED, tickCounter, false,
					cam, view, projection, fog, fogColor, true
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
		} finally {
			renderingMirror.set(false);
		}
	}

	/**
	 * 对角线合成：将镜子 FBO 的内容拷贝到主 framebuffer 的左下三角区域。
	 * 对角线从屏幕左下到右上，左边 = 镜子视角，右边 = 主视角。
	 * 由 HUD overlay 在 main world render 完成后调用。
	 */
	public static void renderDiagonalSplit(GuiGraphics context) {
		Minecraft client = Minecraft.getInstance();
		if (fullMirrorFbo == null) return;
		if (!MirrorClientManager.isActive()) return;

		var mainFb = client.getMainRenderTarget();
		int fbw = mainFb.width;
		int fbh = mainFb.height;

		if (fullMirrorFbo.width != fbw || fullMirrorFbo.height != fbh) return;

		MirrorFramebufferCompositor.renderDiagonalSplit(fullMirrorFbo, mainFb);
	}

	private static TextureTarget resizeFbo(TextureTarget fbo, String name, int w, int h) {
		if (fbo == null || fbo.width != w || fbo.height != h) {
			if (fbo != null) fbo.destroyBuffers();
			return new TextureTarget(name, w, h, true);
		}
		return fbo;
	}

	public static void cleanup() {
		if (fullMirrorFbo != null) {
			fullMirrorFbo.destroyBuffers();
			fullMirrorFbo = null;
		}
		MirrorFramebufferCompositor.cleanup();
	}
}
