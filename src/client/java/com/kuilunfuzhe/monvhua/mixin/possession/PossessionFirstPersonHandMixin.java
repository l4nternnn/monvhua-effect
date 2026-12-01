package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class PossessionFirstPersonHandMixin {
    @Unique private boolean monvhua$overridingPose;
    @Unique private float monvhua$yaw;
    @Unique private float monvhua$pitch;
    @Unique private float monvhua$lastYaw;
    @Unique private float monvhua$lastPitch;
    @Unique private float monvhua$renderYaw;
    @Unique private float monvhua$renderPitch;
    @Unique private float monvhua$lastRenderYaw;
    @Unique private float monvhua$lastRenderPitch;

    @Inject(
            method = "renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/player/LocalPlayer;I)V",
            at = @At("HEAD")
    )
    private void monvhua$usePossessionViewPose(float tickDelta, PoseStack matrices,
                                               MultiBufferSource.BufferSource vertexConsumers,
                                               LocalPlayer player, int light, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        Entity camera = client.cameraEntity;
        if (!PossessionClient.isActive() || player != client.player || camera == null || camera == player) {
            return;
        }

        monvhua$overridingPose = true;
        monvhua$yaw = player.getYRot();
        monvhua$pitch = player.getXRot();
        monvhua$lastYaw = player.yRotO;
        monvhua$lastPitch = player.xRotO;
        monvhua$renderYaw = player.yBob;
        monvhua$renderPitch = player.xBob;
        monvhua$lastRenderYaw = player.yBobO;
        monvhua$lastRenderPitch = player.xBobO;

        player.yRotO = camera.yRotO;
        player.xRotO = camera.xRotO;
        player.setYRot(camera.getYRot());
        player.setXRot(camera.getXRot());
        player.yBobO = camera.yRotO;
        player.xBobO = camera.xRotO;
        player.yBob = camera.getYRot();
        player.xBob = camera.getXRot();
    }

    @Inject(
            method = "renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/player/LocalPlayer;I)V",
            at = @At("RETURN")
    )
    private void monvhua$restoreControllerViewPose(float tickDelta, PoseStack matrices,
                                                    MultiBufferSource.BufferSource vertexConsumers,
                                                    LocalPlayer player, int light, CallbackInfo ci) {
        if (!monvhua$overridingPose) {
            return;
        }
        player.setYRot(monvhua$yaw);
        player.setXRot(monvhua$pitch);
        player.yRotO = monvhua$lastYaw;
        player.xRotO = monvhua$lastPitch;
        player.yBob = monvhua$renderYaw;
        player.xBob = monvhua$renderPitch;
        player.yBobO = monvhua$lastRenderYaw;
        player.xBobO = monvhua$lastRenderPitch;
        monvhua$overridingPose = false;
    }
}
