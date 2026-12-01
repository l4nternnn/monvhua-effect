package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PossessionMovementMixin {
    @Inject(method = "aiStep", at = @At("HEAD"))
    private void monvhua$restorePossessionMovement(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer target) {
            PossessionManager.prepareTargetMovement(target);
        }
    }
}
