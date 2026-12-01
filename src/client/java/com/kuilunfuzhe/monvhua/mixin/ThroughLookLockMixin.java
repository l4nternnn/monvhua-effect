package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.through.ThroughClientManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class ThroughLookLockMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void monvhua$cancelLookWhenSecrecyPhaseLocked(double cursorDeltaX, double cursorDeltaY, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == (Entity) (Object) this && ThroughClientManager.isPhaseLocked()) {
            ci.cancel();
        }
    }
}
