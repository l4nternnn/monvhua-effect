package com.kuilunfuzhe.monvhua.mixin.sidehotbar;

import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbar;
import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbarSelection;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Inventory.class)
abstract class SideHotbarClientInventoryMixin {
    @Shadow @Final public Player player;

    @Inject(method = "setSelectedSlot", at = @At("HEAD"))
    private void monvhua$sendExitSideSelection(int slot, CallbackInfo ci) {
        var minecraft = Minecraft.getInstance();
        if (player != minecraft.player || SideHotbar.selected(player) < 0 || !Inventory.isHotbarSlot(slot)
            || !ClientPlayNetworking.canSend(SideHotbarSelection.TYPE)) return;
        var connection = minecraft.getConnection();
        if (connection != null) connection.send(new ServerboundSetCarriedItemPacket(slot));
    }
}
