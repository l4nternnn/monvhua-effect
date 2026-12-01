package com.kuilunfuzhe.monvhua.mixin.gravity;

import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityClientEngine;
import com.kuilunfuzhe.monvhua.features.possession.PossessionClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GravityCrosshairTargetMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "pick(F)V", at = @At("RETURN"))
    private void monvhua$updateSurfaceGravityCrosshairTarget(float tickProgress, CallbackInfo ci) {
        if (PossessionClient.isActive()
                || minecraft.player == null
                || !SurfaceGravityClientEngine.isActive(minecraft.player)) {
            return;
        }
        HitResult hit = SurfaceGravityClientEngine.raycast(minecraft, tickProgress);
        if (hit == null) {
            return;
        }
        minecraft.hitResult = hit;
        Entity target = hit instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
        minecraft.crosshairPickEntity = target;
    }
}
