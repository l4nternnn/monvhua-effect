package com.kuilunfuzhe.monvhua.mixin.gravity;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityClientEngine;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class GravityCameraMixin {
    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract float getMaxZoom(float desiredCameraDistance);

    @Shadow
    private Vec3 position;

    @Shadow
    private float eyeHeightOld;

    @Shadow
    private float eyeHeight;

    @Shadow
    @Final
    private Quaternionf rotation;

    @Shadow
    @Final
    private Vector3f forwards;

    @Shadow
    @Final
    private Vector3f up;

    @Shadow
    @Final
    private Vector3f left;

    @Inject(method = "setup", at = @At("RETURN"))
    private void monvhua$rollCameraInInvertedArea(BlockGetter area, Entity focusedEntity, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && focusedEntity == client.player && SurfaceGravityClientEngine.isActive(focusedEntity)) {
            SurfaceGravityClientEngine.applyCamera(focusedEntity, this.rotation, this.forwards, this.up, this.left, inverseView);
            Vec3 surfaceEye = SurfaceGravityClientEngine.eyePos(focusedEntity, tickProgress);
            if (!thirdPerson) {
                this.setPosition(surfaceEye.x, surfaceEye.y, surfaceEye.z);
                return;
            }

            this.setPosition(surfaceEye.x, surfaceEye.y, surfaceEye.z);
            float cameraDistance = this.getMaxZoom(4.0F);
            Vec3 cameraBack = SurfaceGravityClientEngine.look(focusedEntity).scale(-cameraDistance);
            if (inverseView) {
                cameraBack = cameraBack.scale(-1.0D);
            }
            this.setPosition(surfaceEye.x + cameraBack.x, surfaceEye.y + cameraBack.y, surfaceEye.z + cameraBack.z);
            return;
        }

        if (client.player == null || focusedEntity != client.player || !GravityMagic.isInInvertedArea(focusedEntity)) {
            return;
        }

        this.rotation.rotateZ((float) Math.PI);
        this.up.negate();
        this.left.negate();

        Vec3 lerpedPos = focusedEntity.getPosition(tickProgress);
        double invertedEyeY = lerpedPos.y + focusedEntity.getBbHeight() - focusedEntity.getEyeHeight(focusedEntity.getPose());
        if (!thirdPerson) {
            this.setPosition(lerpedPos.x, invertedEyeY, lerpedPos.z);
            return;
        }

        double vanillaEyeY = Mth.lerp(tickProgress, this.eyeHeightOld, this.eyeHeight) + lerpedPos.y;
        double deltaY = invertedEyeY - vanillaEyeY;
        this.setPosition(this.position.x, this.position.y + deltaY, this.position.z);
    }
}
