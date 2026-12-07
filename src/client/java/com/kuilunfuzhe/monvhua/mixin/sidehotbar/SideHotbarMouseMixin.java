package com.kuilunfuzhe.monvhua.mixin.sidehotbar;

import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbar;
import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbarSelection;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.ScrollWheelHandler;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MouseHandler.class)
abstract class SideHotbarMouseMixin {
    @Redirect(method = "onScroll", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/ScrollWheelHandler;getNextScrollWheelSelection(DII)I"))
    private int monvhua$nextSlot(double amount, int vanillaSlot, int vanillaSize) {
        var player = Minecraft.getInstance().player;
        if (player == null || !SideHotbar.isAvailable(player) || !player.isAlive()
            || !ClientPlayNetworking.canSend(SideHotbarSelection.TYPE)) {
            return ScrollWheelHandler.getNextScrollWheelSelection(amount, vanillaSlot, vanillaSize);
        }
        int extra = SideHotbar.selected(player);
        int current = extra >= 0 ? extra : vanillaSlot + SideHotbar.SIZE;
        int next = ScrollWheelHandler.getNextScrollWheelSelection(amount, current, vanillaSize + SideHotbar.SIZE);
        return next < SideHotbar.SIZE ? vanillaSize + next : next - SideHotbar.SIZE;
    }

    @Redirect(method = "onScroll", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Inventory;setSelectedSlot(I)V"))
    private void monvhua$applySlot(Inventory inventory, int slot) {
        if (slot < Inventory.getSelectionSize()) {
            inventory.setSelectedSlot(slot);
            return;
        }
        var gameMode = Minecraft.getInstance().gameMode;
        if (gameMode == null) return;
        ((SideHotbarGameModeAccessor) gameMode).monvhua$sendVanillaSelection();
        int extra = slot - Inventory.getSelectionSize();
        SideHotbar.select(inventory.player, extra);
        ClientPlayNetworking.send(new SideHotbarSelection(extra));
    }
}
