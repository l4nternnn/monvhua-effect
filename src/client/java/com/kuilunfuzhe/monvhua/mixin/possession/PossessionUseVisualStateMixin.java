package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionClient;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LocalPlayer.class)
public abstract class PossessionUseVisualStateMixin {
    @Redirect(
            method = "onSyncedDataUpdated(Lnet/minecraft/network/syncher/EntityDataAccessor;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;stopUsingItem()V"
            )
    )
    private void monvhua$preservePossessionUseVisual(LocalPlayer player) {
        if (!PossessionClient.isVisualUsing()) {
            player.stopUsingItem();
        }
    }
}
