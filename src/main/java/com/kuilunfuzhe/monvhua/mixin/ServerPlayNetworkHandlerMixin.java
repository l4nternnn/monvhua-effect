package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.imitate.ImitateManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import com.kuilunfuzhe.monvhua.features.hold_hands.HoldHandsManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerPlayNetworkHandlerMixin {

    @Shadow
    public ServerPlayer player;

    @Inject(method = "handlePlayerInput", at = @At("HEAD"))
    private void monvhua$recordHoldHandsInput(ServerboundPlayerInputPacket packet, CallbackInfo ci) {
        HoldHandsManager.onInputReceived(player, packet.input());
    }

    @ModifyArg(
            method = "broadcastChatMessage",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/players/PlayerList;broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/ChatType$Bound;)V"
            ),
            index = 0
    )
    private PlayerChatMessage monvhua$decorateImitateMessage(PlayerChatMessage message) {
        if (!ImitateManager.isImitating(player)) {
            return message;
        }

        Component content = Component.empty()
                .append(Component.literal("\n"))
                .append(Component.literal(" └─ ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(message.signedContent()));
        return message.withUnsignedContent(content);
    }

    @ModifyArg(
            method = "broadcastChatMessage",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/players/PlayerList;broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/ChatType$Bound;)V"
            ),
            index = 2
    )
    private ChatType.Bound monvhua$decorateImitateName(ChatType.Bound parameters) {
        if (!ImitateManager.isImitating(player)) {
            return parameters;
        }

        String roleName = ImitateManager.getImitateName(player);
        if (roleName == null) {
            return parameters;
        }

        return new ChatType.Bound(parameters.chatType(), ImitateManager.getColoredRoleName(roleName), parameters.targetName());
    }
}
