package com.kuilunfuzhe.monvhua.mixin.sidehotbar;

import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbar;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class SideHotbarSwapMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handlePlayerAction", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/server/level/ServerPlayer;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"),
        cancellable = true)
    private void monvhua$validateOffhandSwap(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        if (SideHotbar.selected(player) >= 0 && !SideHotbar.canPlace(player, player.getOffhandItem())) ci.cancel();
    }
}
