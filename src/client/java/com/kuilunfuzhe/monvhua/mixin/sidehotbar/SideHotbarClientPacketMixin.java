package com.kuilunfuzhe.monvhua.mixin.sidehotbar;

import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class SideHotbarClientPacketMixin {
    @Inject(method = "handleSetHeldSlot", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Inventory;setSelectedSlot(I)V"))
    private void monvhua$acceptServerSelection(ClientboundSetHeldSlotPacket packet, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null) SideHotbar.select(player, -1);
    }

    @Inject(method = "handlePlayerAbilities", at = @At("TAIL"))
    private void monvhua$clearUnavailableSelection(ClientboundPlayerAbilitiesPacket packet, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null && !SideHotbar.isAvailable(player)) SideHotbar.select(player, -1);
    }
}
