package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.InvertedBlockShapeTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class InvertedBlockShapeMixin {
    @Inject(method = "getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("RETURN"), cancellable = true)
    private void monvhua$mirrorOutlineShape(BlockGetter world, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(monvhua$mirrorShape(cir.getReturnValue(), world, pos));
    }

    @Inject(method = "getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("RETURN"), cancellable = true)
    private void monvhua$mirrorOutlineShape(BlockGetter world, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(monvhua$mirrorShape(cir.getReturnValue(), world, pos, context));
    }

    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("RETURN"), cancellable = true)
    private void monvhua$mirrorCollisionShape(BlockGetter world, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(monvhua$mirrorShape(cir.getReturnValue(), world, pos));
    }

    @Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("RETURN"), cancellable = true)
    private void monvhua$mirrorCollisionShape(BlockGetter world, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(monvhua$mirrorShape(cir.getReturnValue(), world, pos, context));
    }

    @Inject(method = "getVisualShape", at = @At("RETURN"), cancellable = true)
    private void monvhua$mirrorCameraCollisionShape(BlockGetter world, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(monvhua$mirrorShape(cir.getReturnValue(), world, pos, context));
    }

    @Inject(method = "getInteractionShape", at = @At("RETURN"), cancellable = true)
    private void monvhua$mirrorRaycastShape(BlockGetter world, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(monvhua$mirrorShape(cir.getReturnValue(), world, pos));
    }

    @Inject(method = "getBlockSupportShape", at = @At("RETURN"), cancellable = true)
    private void monvhua$mirrorSidesShape(BlockGetter world, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(monvhua$mirrorShape(cir.getReturnValue(), world, pos));
    }

    @Inject(method = "getEntityInsideCollisionShape", at = @At("RETURN"), cancellable = true)
    private void monvhua$mirrorInsideCollisionShape(BlockGetter world, BlockPos pos, Entity entity, CallbackInfoReturnable<VoxelShape> cir) {
        cir.setReturnValue(monvhua$mirrorShape(cir.getReturnValue(), world, pos));
    }

    private VoxelShape monvhua$mirrorShape(VoxelShape shape, BlockGetter world, BlockPos pos) {
        return InvertedBlockShapeTransform.shouldMirror(world, pos) ? InvertedBlockShapeTransform.mirror(shape) : shape;
    }

    private VoxelShape monvhua$mirrorShape(VoxelShape shape, BlockGetter world, BlockPos pos, CollisionContext context) {
        return monvhua$shouldMirror(world, pos, context) ? InvertedBlockShapeTransform.mirror(shape) : shape;
    }

    private boolean monvhua$shouldMirror(BlockGetter world, BlockPos pos, CollisionContext context) {
        if (InvertedBlockShapeTransform.shouldMirror(world, pos)) {
            return true;
        }
        if (context instanceof EntityCollisionContext entityContext) {
            Entity entity = entityContext.getEntity();
            return entity != null && GravityMagic.isInInvertedArea(entity);
        }
        return false;
    }
}
