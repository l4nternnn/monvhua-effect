package com.kuilunfuzhe.monvhua.mixin.multiple_perspectives;

import com.kuilunfuzhe.monvhua.features.evil_eyes.ClairvoyanceViewportRenderer;
import com.kuilunfuzhe.monvhua.features.mirror.FramebufferOverride;
import com.kuilunfuzhe.monvhua.features.mirror.MirrorViewportRenderer;
import com.kuilunfuzhe.monvhua.features.portal.client.PortalFramebufferOverride;
import com.kuilunfuzhe.monvhua.features.portal.client.PortalFramebufferRenderer;
import com.kuilunfuzhe.monvhua.renderer.activity.UiActivityBubbleRenderer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class WorldRendererHookMixin {
	@Inject(method = "renderLevel", at = @At("HEAD"))
	private void monvhua$preparePortalPerspective(
		GraphicsResourceAllocator allocator,
		DeltaTracker tickCounter,
		boolean renderBlockOutline,
		Camera camera,
		Matrix4f positionMatrix,
		Matrix4f projectionMatrix,
		GpuBufferSlice fog,
		Vector4f fogColor,
		boolean shouldRenderSky,
		CallbackInfo ci
	) {
		if (FramebufferOverride.getOverride() != null || PortalFramebufferOverride.get() != null) {
			return;
		}
	}

	@Inject(method = "renderLevel", at = @At("TAIL"))
	private void monvhua$renderMirrorPerspective(
		GraphicsResourceAllocator allocator,
		DeltaTracker tickCounter,
		boolean renderBlockOutline,
		Camera camera,
		Matrix4f positionMatrix,
		Matrix4f projectionMatrix,
		GpuBufferSlice fog,
		Vector4f fogColor,
		boolean shouldRenderSky,
		CallbackInfo ci
	) {
		if (FramebufferOverride.getOverride() != null || PortalFramebufferOverride.get() != null) {
			return;
		}
		UiActivityBubbleRenderer.renderPostProcess();
		PortalFramebufferRenderer.renderNearestPortal(
			tickCounter,
			camera,
			positionMatrix,
			projectionMatrix
		);
		MirrorViewportRenderer.renderFullScreenMirror(tickCounter, fog, fogColor, camera, positionMatrix, projectionMatrix);
		if (ClairvoyanceViewportRenderer.shouldRenderPreviewWorld()) {
			ClairvoyanceViewportRenderer.renderPreviewWorld(tickCounter, fog, fogColor, camera, positionMatrix, projectionMatrix);
		}
	}
}
