package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.imitate.ImitateManager;
import com.kuilunfuzhe.monvhua.network.imitate.SilenceServerManager;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.OutgoingChatMessage;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

@Mixin(value = PlayerList.class, priority = 2000)
public abstract class PlayerManagerMixin {
    @Shadow
    public abstract List<ServerPlayer> getPlayers();

    @Inject(
            method = "broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/ChatType$Bound;)V",
            at = @At("HEAD")
    )
    private void monvhua$sendAreaImitateBeforeChatLimit(PlayerChatMessage message, ServerPlayer sender, ChatType.Bound parameters, CallbackInfo ci) {
        if (sender == null || !ImitateManager.hasAreaImitate(sender)) {
            return;
        }

        String roleName = ImitateManager.getAreaImitateName(sender);
        if (roleName == null) {
            return;
        }

        Component content = message.decoratedContent();
        String signedContent = message.signedContent();
        for (ServerPlayer recipient : getPlayers()) {
            if (recipient.equals(sender) || !ImitateManager.isInAreaImitateArea(recipient, sender)) {
                continue;
            }

            boolean silenced = SilenceServerManager.isPlayerSilenced(recipient.getUUID());
            Component visibleContent = silenced ? monvhua$createGarbledText(content.getString()) : content;
            Component areaMessage = monvhua$createChatContent(ImitateManager.getColoredRoleName(roleName), visibleContent);
            recipient.connection.send(new ClientboundSystemChatPacket(areaMessage, false));
            ImitateManager.markAreaImitateSupplementalChat(recipient, signedContent);
        }
    }

    @WrapOperation(
            method = "broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Ljava/util/function/Predicate;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/ChatType$Bound;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;sendChatMessage(Lnet/minecraft/network/chat/OutgoingChatMessage;ZLnet/minecraft/network/chat/ChatType$Bound;)V"
            )
    )
    private void monvhua$handleImitateChatRecipient(
            ServerPlayer recipient,
            OutgoingChatMessage message,
            boolean filterMaskEnabled,
            ChatType.Bound parameters,
            Operation<Void> original,
            PlayerChatMessage signedMessage,
            Predicate<ServerPlayer> shouldSendFiltered,
            ServerPlayer sender,
            ChatType.Bound originalParameters
    ) {
        String roleName = monvhua$getVisibleRoleName(recipient, sender);
        boolean imitateStyled = roleName != null;

        OutgoingChatMessage recipientMessage = message;
        ChatType.Bound recipientParameters = monvhua$decorateImitateName(parameters, roleName);
        if (SilenceServerManager.isPlayerSilenced(recipient.getUUID())) {
            recipientMessage = OutgoingChatMessage.create(signedMessage.withUnsignedContent(monvhua$createSilenceContent(message.content(), imitateStyled)));
        } else if (imitateStyled) {
            recipientMessage = OutgoingChatMessage.create(signedMessage.withUnsignedContent(monvhua$createImitateContent(message.content())));
        }

        original.call(recipient, recipientMessage, filterMaskEnabled, recipientParameters);
    }

    private ChatType.Bound monvhua$decorateImitateName(ChatType.Bound parameters, String roleName) {
        if (roleName == null) {
            return parameters;
        }

        return new ChatType.Bound(parameters.chatType(), ImitateManager.getColoredRoleName(roleName), parameters.targetName());
    }

    private String monvhua$getVisibleRoleName(ServerPlayer recipient, ServerPlayer sender) {
        if (sender == null) {
            return null;
        }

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

    private Component monvhua$createImitateContent(Component content) {
        return Component.empty()
                .append(Component.literal("\n"))
                .append(Component.literal(" └─ ").withStyle(ChatFormatting.GRAY))
                .append(content);
    }

    private Component monvhua$createSilenceContent(Component content, boolean imitateStyled) {
        Component garbledText = monvhua$createGarbledText(content.getString());

        if (imitateStyled) {
            return monvhua$createImitateContent(garbledText);
        }

        return garbledText;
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
