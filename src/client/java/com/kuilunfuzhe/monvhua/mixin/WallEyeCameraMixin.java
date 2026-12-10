package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.evil_eyes.watch.CameraWatchClientHandler;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class WallEyeCameraMixin {
    @Shadow protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("RETURN"))
    private void monvhua$fixWallEyePosition(BlockGetter world, Entity focusedEntity, boolean thirdPerson,
                                           boolean inverseView, float tickProgress, CallbackInfo callback) {
        Vec3 fixed = CameraWatchClientHandler.fixedPosition(focusedEntity);
        if (fixed != null) setPosition(fixed.x, fixed.y, fixed.z);
    }
}
