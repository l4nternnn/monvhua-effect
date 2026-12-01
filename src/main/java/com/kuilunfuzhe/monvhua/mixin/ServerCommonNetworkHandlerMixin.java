package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.imitate.ImitateManager;
import com.kuilunfuzhe.monvhua.network.imitate.SilenceServerManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

@Mixin(value = ServerCommonPacketListenerImpl.class, priority = 100)
public abstract class ServerCommonNetworkHandlerMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void monvhua$suppressAreaImitateDuplicate(Packet<?> packet, CallbackInfo ci) {
        if (!(packet instanceof ClientboundSystemChatPacket gameMessage) || gameMessage.overlay()) {
            return;
        }
        if (!((Object) this instanceof ServerGamePacketListenerImpl networkHandler)) {
            return;
        }
        if (ImitateManager.consumeAreaImitateSupplementalDuplicate(networkHandler.player, gameMessage.content())) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), argsOnly = true)
    private Packet<?> monvhua$rewriteChatLimitGameMessage(Packet<?> packet) {
        if (!(packet instanceof ClientboundSystemChatPacket gameMessage) || gameMessage.overlay()) {
            return packet;
        }
        if (!((Object) this instanceof ServerGamePacketListenerImpl networkHandler)) {
            return packet;
        }

        ServerPlayer recipient = networkHandler.player;
        ServerPlayer sender = monvhua$findChatLimitSender(recipient, gameMessage.content());
        if (sender == null) {
            return packet;
        }

        Component messageContent = monvhua$extractChatLimitMessageContent(gameMessage.content());
        if (messageContent == null) {
            return packet;
        }

        String roleName = monvhua$getVisibleRoleName(recipient, sender);
        boolean imitateStyled = roleName != null;
        boolean silenced = SilenceServerManager.isPlayerSilenced(recipient.getUUID());
        if (!imitateStyled && !silenced) {
            return packet;
        }

        Component visibleName = imitateStyled ? ImitateManager.getColoredRoleName(roleName) : sender.getDisplayName();
        Component visibleContent = silenced ? monvhua$createGarbledText(messageContent.getString()) : messageContent;
        return new ClientboundSystemChatPacket(monvhua$createChatContent(visibleName, visibleContent), gameMessage.overlay());
    }

    private ServerPlayer monvhua$findChatLimitSender(ServerPlayer recipient, Component content) {
        List<Component> siblings = content.getSiblings();
        if (siblings.isEmpty()) {
            return null;
        }

        String visibleName = siblings.get(0).getString();
        if (visibleName.isEmpty() || !content.getString().contains("\n")) {
            return null;
        }

        for (ServerPlayer player : recipient.getServer().getPlayerList().getPlayers()) {
            if (visibleName.equals(player.getDisplayName().getString()) || visibleName.equals(player.getName().getString())) {
                return player;
            }
        }
        return null;
    }

    private Component monvhua$extractChatLimitMessageContent(Component content) {
        List<Component> siblings = content.getSiblings();
        if (siblings.size() >= 4) {
            Component result = Component.empty();
            for (int i = 3; i < siblings.size(); i++) {
                result = result.copy().append(siblings.get(i));
            }
            return result;
        }

        String string = content.getString();
        int newline = string.indexOf('\n');
        if (newline < 0 || newline + 1 >= string.length()) {
            return null;
        }

        String line = string.substring(newline + 1).trim();
        int split = line.indexOf(' ');
        if (split >= 0 && split + 1 < line.length()) {
            return Component.literal(line.substring(split + 1));
        }
        return Component.literal(line);
    }

    private String monvhua$getVisibleRoleName(ServerPlayer recipient, ServerPlayer sender) {
        if (monvhua$isAreaImitateVisibleTo(recipient, sender)) {
            return ImitateManager.getAreaImitateName(sender);
        }

        return ImitateManager.getImitateName(sender);
    }

    private boolean monvhua$isAreaImitateVisibleTo(ServerPlayer recipient, ServerPlayer sender) {
        if (!ImitateManager.hasAreaImitate(sender)) {
            return false;
        }
        return ImitateManager.isInAreaImitateArea(recipient, sender);
    }

    private Component monvhua$createChatContent(Component visibleName, Component visibleContent) {
        return Component.empty()
                .append(visibleName)
                .append(Component.literal("\n"))
                .append(Component.literal(" └─ ").withStyle(ChatFormatting.GRAY))
                .append(visibleContent);
    }

    private Component monvhua$createGarbledText(String text) {
        return Component.literal(monvhua$garbleText(text))
                .withStyle(ChatFormatting.OBFUSCATED)
                .withStyle(ChatFormatting.RED);
    }

    private String monvhua$garbleText(String text) {
        StringBuilder garbled = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (Character.isWhitespace(c)) {
                garbled.append(c);
            } else if (Character.isLetter(c)) {
                garbled.append((char) ('A' + (int) (Math.random() * 26)));
            } else if (Character.isDigit(c)) {
                garbled.append((char) ('0' + (int) (Math.random() * 10)));
            } else {
                garbled.append(c);
            }
        }
        return garbled.toString();
    }
}
