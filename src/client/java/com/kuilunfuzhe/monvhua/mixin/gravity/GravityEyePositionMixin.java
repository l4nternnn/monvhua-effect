package com.kuilunfuzhe.monvhua.mixin.gravity;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class GravityEyePositionMixin {
    @Shadow
    public abstract double getX();

    @Shadow
    public abstract double getY();

    @Shadow
    public abstract double getZ();

    @Shadow
    public double xo;

    @Shadow
    public double yo;

    @Shadow
    public double zo;

    @Shadow
    public abstract float getBbHeight();

    @Shadow
    public abstract float getEyeHeight();

    @Shadow
    public abstract float getEyeHeight(Pose pose);

    @Shadow
    public abstract Pose getPose();

    @Inject(method = "getEyeY", at = @At("HEAD"), cancellable = true)
    private void monvhua$getInvertedEyeY(CallbackInfoReturnable<Double> cir) {
        Entity entity = (Entity) (Object) this;
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection != null && downDirection != Direction.DOWN) {
            cir.setReturnValue(GravityMagic.getSurfaceEyePos(entity, 1.0F).y);
            return;
        }
        if (isLocalInvertedPlayer(entity)) {
            cir.setReturnValue(invertedEyeY(this.getY()));
        }
    }

    @Inject(method = "getEyePosition(F)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true)
    private void monvhua$getInvertedCameraPosVec(float tickProgress, CallbackInfoReturnable<Vec3> cir) {
        Entity entity = (Entity) (Object) this;
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection != null && downDirection != Direction.DOWN) {
            cir.setReturnValue(GravityMagic.getSurfaceEyePos(entity, tickProgress));
            return;
        }
        if (!isLocalInvertedPlayer(entity)) {
            return;
        }

        double x = Mth.lerp(tickProgress, this.xo, this.getX());
        double y = Mth.lerp(tickProgress, this.yo, this.getY());
        double z = Mth.lerp(tickProgress, this.zo, this.getZ());
        cir.setReturnValue(new Vec3(x, invertedEyeY(y), z));
    }

    private double invertedEyeY(double baseY) {
        return baseY + this.getBbHeight() - this.getEyeHeight(this.getPose());
    }

    private static boolean isLocalInvertedPlayer(Entity entity) {
        Minecraft client = Minecraft.getInstance();
        return client.player == entity && GravityMagic.isInInvertedArea(entity);
    }

}
