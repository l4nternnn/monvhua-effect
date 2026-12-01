package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Inventory.class)
public abstract class PossessionSelectedSlotMixin {
    @Shadow @Final private Player player;
    @Shadow private int selected;

    @Inject(method = "setSelectedSlot", at = @At("HEAD"), cancellable = true)
    private void monvhua$redirectPossessionSelectedSlot(int slot, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        int lockedSlot = PossessionClient.getLockedWandSlot();
        if (!PossessionClient.isActive() || player != client.player || lockedSlot < 0) {
            return;
        }

        if (slot != lockedSlot) {
            PossessionClient.requestTargetSlot(slot);
        }
        selected = lockedSlot;
        ci.cancel();
    }
}
