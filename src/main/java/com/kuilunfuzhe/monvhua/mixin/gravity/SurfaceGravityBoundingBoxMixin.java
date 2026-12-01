package com.kuilunfuzhe.monvhua.mixin.gravity;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityCollision;
import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityEngine;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

@Mixin(Entity.class)
public abstract class SurfaceGravityBoundingBoxMixin {
    @Unique
    private boolean monvhua$refreshingSurfaceGravityBox;
    @Unique
    private Direction monvhua$dimensionsSurfaceDirection;
    @Unique
    private Vec3 monvhua$dimensionsSurfaceAnchor;

    @Inject(method = "makeBoundingBox(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/AABB;", at = @At("HEAD"), cancellable = true)
    private void monvhua$calculateSurfaceGravityBoundingBox(Vec3 pos, CallbackInfoReturnable<AABB> cir) {
        Entity entity = (Entity) (Object) this;
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection == null || downDirection == Direction.DOWN) {
            return;
        }
        cir.setReturnValue(SurfaceGravityCollision.boxAt(entity, downDirection, pos));
    }

    @Inject(method = "setPos(DDD)V", at = @At("RETURN"))
    private void monvhua$refreshSurfaceGravityBoxAfterPosition(double x, double y, double z, CallbackInfo ci) {
        monvhua$refreshSurfaceGravityBox();
    }

    @Inject(method = "teleportSetPosition(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;)V", at = @At("RETURN"))
    private void monvhua$refreshSurfaceGravityBoxAfterPlayerPosition(PositionMoveRotation position, Set<Relative> flags, CallbackInfo ci) {
        monvhua$refreshSurfaceGravityBox();
    }

    @Inject(method = "reapplyPosition", at = @At("RETURN"))
    private void monvhua$refreshSurfaceGravityBoxAfterRefreshPosition(CallbackInfo ci) {
        monvhua$refreshSurfaceGravityBox();
    }

    @Inject(method = "refreshDimensions", at = @At("HEAD"))
    private void monvhua$captureSurfaceGravityAnchorBeforeDimensions(CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection == null || downDirection == Direction.DOWN) {
            monvhua$dimensionsSurfaceDirection = null;
            monvhua$dimensionsSurfaceAnchor = null;
            return;
        }
        monvhua$dimensionsSurfaceDirection = downDirection;
        monvhua$dimensionsSurfaceAnchor = SurfaceGravityCollision.anchorFromBox(downDirection, entity.getBoundingBox());
    }

    @Inject(method = "refreshDimensions", at = @At("RETURN"))
    private void monvhua$refreshSurfaceGravityBoxAfterDimensions(CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection == null || downDirection == Direction.DOWN) {
            monvhua$dimensionsSurfaceDirection = null;
            monvhua$dimensionsSurfaceAnchor = null;
            return;
        }
        Vec3 anchor = downDirection == monvhua$dimensionsSurfaceDirection
                ? monvhua$dimensionsSurfaceAnchor
                : null;
        monvhua$dimensionsSurfaceDirection = null;
        monvhua$dimensionsSurfaceAnchor = null;
        if (anchor != null) {
            SurfaceGravityCollision.setAnchorAndRefreshBox(entity, downDirection, anchor);
        } else {
            monvhua$refreshSurfaceGravityBox();
        }
    }

    @Unique
    private void monvhua$refreshSurfaceGravityBox() {
        if (monvhua$refreshingSurfaceGravityBox) {
            return;
        }
        Entity entity = (Entity) (Object) this;
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection == null || downDirection == Direction.DOWN) {
            return;
        }
        monvhua$refreshingSurfaceGravityBox = true;
        SurfaceGravityCollision.refreshBox(entity, downDirection);
        monvhua$refreshingSurfaceGravityBox = false;
    }

    @Inject(method = "getEyePosition()Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true)
    private void monvhua$getSurfaceGravityEyePos(CallbackInfoReturnable<Vec3> cir) {
        Entity entity = (Entity) (Object) this;
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection == null || downDirection == Direction.DOWN) {
            return;
        }
        cir.setReturnValue(GravityMagic.getSurfaceEyePos(entity, 1.0F));
    }

    @Inject(method = "getViewVector", at = @At("HEAD"), cancellable = true)
    private void monvhua$getSurfaceGravityRotationVec(float tickProgress, CallbackInfoReturnable<Vec3> cir) {
        Entity entity = (Entity) (Object) this;
        if (!GravityMagic.hasNonNormalSurfaceGravity(entity)) {
            return;
        }
        cir.setReturnValue(GravityMagic.getSurfaceLook(entity));
    }

    @Inject(method = "getOnPosLegacy", at = @At("HEAD"), cancellable = true)
    private void monvhua$getSurfaceGravityLandingPos(CallbackInfoReturnable<BlockPos> cir) {
        Entity entity = (Entity) (Object) this;
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection == null || downDirection == Direction.DOWN) {
            return;
        }
        BlockPos pos = SurfaceGravityEngine.getSurfaceLandingPos(entity, downDirection, 0.2F);
        if (pos != null) {
            cir.setReturnValue(pos);
        }
    }

    @Inject(method = "getOnPos()Lnet/minecraft/core/BlockPos;", at = @At("HEAD"), cancellable = true)
    private void monvhua$getSurfaceGravitySteppingPos(CallbackInfoReturnable<BlockPos> cir) {
        Entity entity = (Entity) (Object) this;
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection == null || downDirection == Direction.DOWN) {
            return;
        }
        BlockPos pos = SurfaceGravityEngine.getSurfaceLandingPos(entity, downDirection, 1.0E-5F);
        if (pos != null) {
            cir.setReturnValue(pos);
        }
    }
}
