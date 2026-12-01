package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.gravity.InvertedBedVertexConsumerProvider;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BedRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BedRenderer.class)
public abstract class InvertedBedBlockEntityRendererMixin {
    @Unique
    private boolean monvhua$mirroredBed;

    @Inject(
            method = "render(Lnet/minecraft/world/level/block/entity/BedBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/world/phys/Vec3;)V",
            at = @At("HEAD")
    )
    private void monvhua$mirrorInvertedBedModel(BedBlockEntity bed, float tickProgress, PoseStack matrices, MultiBufferSource vertexConsumers,
                                                int light, int overlay, Vec3 cameraPos, CallbackInfo ci) {
        monvhua$mirroredBed = monvhua$isInInvertedBedArea(bed);
        if (!monvhua$mirroredBed) {
            return;
        }

        matrices.pushPose();
        matrices.translate(0.0D, 1.0D, 0.0D);
        matrices.scale(1.0F, -1.0F, 1.0F);
    }

    @ModifyVariable(
            method = "render(Lnet/minecraft/world/level/block/entity/BedBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/world/phys/Vec3;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private MultiBufferSource monvhua$wrapInvertedBedVertexConsumers(MultiBufferSource vertexConsumers, BedBlockEntity bed) {
        if (monvhua$mirroredBed || monvhua$isInInvertedBedArea(bed)) {
            return new InvertedBedVertexConsumerProvider(vertexConsumers);
        }
        return vertexConsumers;
    }

    @Inject(
            method = "render(Lnet/minecraft/world/level/block/entity/BedBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/world/phys/Vec3;)V",
            at = @At("RETURN")
    )
    private void monvhua$restoreInvertedBedModel(BedBlockEntity bed, float tickProgress, PoseStack matrices, MultiBufferSource vertexConsumers,
                                                 int light, int overlay, Vec3 cameraPos, CallbackInfo ci) {
        if (!monvhua$mirroredBed) {
            return;
        }

        matrices.popPose();
        monvhua$mirroredBed = false;
    }

    @Unique
    private boolean monvhua$isInInvertedBedArea(BedBlockEntity bed) {
        Level world = bed.getLevel();
        if (world == null) {
            return false;
        }

        BlockPos pos = bed.getBlockPos();
        if (GravityMagic.isInInvertedArea(world.dimension(), pos.getCenter())) {
            return true;
        }

        BlockState state = bed.getBlockState();
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) || !state.hasProperty(BlockStateProperties.BED_PART)) {
            return false;
        }

        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Direction otherHalfDirection = state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD ? facing.getOpposite() : facing;
        return GravityMagic.isInInvertedArea(world.dimension(), pos.relative(otherHalfDirection).getCenter());
    }
}
