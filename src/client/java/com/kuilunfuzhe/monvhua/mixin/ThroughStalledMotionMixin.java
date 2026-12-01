package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.through.ThroughClientManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class ThroughStalledMotionMixin {
    @Inject(method = "travel", at = @At("HEAD"))
    private void monvhua$stopStalledMotionBeforeTravel(Vec3 movementInput, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player) {
            ThroughClientManager.stopMotionWhenPhaseMovementStops();
        }
    }

    @Inject(method = "travel", at = @At("TAIL"))
    private void monvhua$stopStalledMotionAfterTravel(Vec3 movementInput, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player) {
            ThroughClientManager.stopMotionWhenPhaseMovementStops();
        }
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void monvhua$stopStalledMotionBeforeTickMovement(CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player) {
            ThroughClientManager.stopMotionWhenPhaseMovementStops();
        }
    }

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void monvhua$stopStalledMotionAfterTickMovement(CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player) {
            ThroughClientManager.stopMotionWhenPhaseMovementStops();
        }
    }
}
