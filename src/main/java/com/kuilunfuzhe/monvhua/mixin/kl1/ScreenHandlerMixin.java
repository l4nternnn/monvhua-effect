package com.kuilunfuzhe.monvhua.mixin.kl1;

import com.kuilunfuzhe.monvhua.features.kl1.Kl1Integration;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
abstract class ScreenHandlerMixin {
    @Inject(method = "clicked", at = @At("RETURN"))
    private void monvhua$slotClicked(int slot, int button, ClickType action, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer) {
            Kl1Integration.inventoryChanged(serverPlayer);
        }
    }

    @Inject(method = "removed", at = @At("RETURN"))
    private void monvhua$closed(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer) {
            Kl1Integration.inventoryChanged(serverPlayer);
        }
    }
}
