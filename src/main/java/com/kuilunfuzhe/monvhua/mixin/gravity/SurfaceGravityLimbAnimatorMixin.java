package com.kuilunfuzhe.monvhua.mixin.gravity;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityBasis;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class SurfaceGravityLimbAnimatorMixin {
    @Shadow
    protected abstract void updateWalkAnimation(float posDelta);

    @Inject(method = "calculateEntityAnimation(Z)V", at = @At("HEAD"), cancellable = true)
    private void monvhua$updateSurfaceGravityLimbs(boolean flutter, CallbackInfo ci) {
        LivingEntity living = (LivingEntity) (Object) this;
        Entity entity = living;
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection == null || downDirection == Direction.DOWN) {
            return;
        }

        if (living.isPassenger() || !living.isAlive()) {
            this.updateWalkAnimation(0.0F);
            ci.cancel();
            return;
        }

        Vec3 delta = new Vec3(
                living.getX() - living.xo,
                living.getY() - living.yo,
                living.getZ() - living.zo
        );
        Vec3 down = SurfaceGravityBasis.directionVector(downDirection);
        float surfaceDistance = (float) SurfaceGravityBasis.reject(delta, down).length();
        this.updateWalkAnimation(surfaceDistance);
        ci.cancel();
    }
}
