package com.kuilunfuzhe.monvhua.mixin.kl1;

import com.kuilunfuzhe.monvhua.features.kl1.Kl1Integration;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenHandler.class)
abstract class ScreenHandlerMixin {
    @Inject(method = "onSlotClick", at = @At("RETURN"))
    private void monvhua$slotClicked(int slot, int button, SlotActionType action, PlayerEntity player, CallbackInfo ci) {
        if (player instanceof ServerPlayerEntity serverPlayer) {
            Kl1Integration.inventoryChanged(serverPlayer);
        }
    }

    @Inject(method = "onClosed", at = @At("RETURN"))
    private void monvhua$closed(PlayerEntity player, CallbackInfo ci) {
        if (player instanceof ServerPlayerEntity serverPlayer) {
            Kl1Integration.inventoryChanged(serverPlayer);
        }
    }
}
