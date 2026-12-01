package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeaconBeamOwner;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

@Mixin(BeaconRenderer.class)
public abstract class InvertedBeaconBlockEntityRendererMixin {
    @Inject(
            method = "render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/world/phys/Vec3;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void monvhua$renderInvertedBeaconBeam(BlockEntity blockEntity, float tickDelta, PoseStack matrices,
                                                  MultiBufferSource vertexConsumers, int light, int overlay,
                                                  Vec3 cameraPos, CallbackInfo ci) {
        Level world = blockEntity.getLevel();
        if (!(blockEntity instanceof BeaconBeamOwner beamEmitter)
                || world == null
                || !GravityMagic.isInInvertedArea(world.dimension(), blockEntity.getBlockPos().getCenter())) {
            return;
        }

        float horizontalDistance = (float) cameraPos.subtract(blockEntity.getBlockPos().getCenter()).horizontalDistance();
        LocalPlayer player = Minecraft.getInstance().player;
        float scale = player != null && player.isScoping() ? 1.0F : Math.max(1.0F, horizontalDistance / 96.0F);
        List<BeaconBeamOwner.Section> segments = beamEmitter.getBeamSections();
        int yOffset = 0;

        for (int i = 0; i < segments.size(); i++) {
            BeaconBeamOwner.Section segment = segments.get(i);
            int height = i == segments.size() - 1 ? BeaconRenderer.MAX_RENDER_Y : segment.getHeight();
            BeaconRenderer.renderBeaconBeam(
                    matrices,
                    vertexConsumers,
                    BeaconRenderer.BEAM_LOCATION,
                    tickDelta,
                    1.0F,
                    world.getGameTime(),
                    -yOffset - height,
                    height,
                    segment.getColor(),
                    0.2F * scale,
                    0.25F * scale
            );
            yOffset += segment.getHeight();
        }

        ci.cancel();
    }
}
