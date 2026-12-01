package com.kuilunfuzhe.monvhua.features.imitate;

import com.kuilunfuzhe.monvhua.client.imitate.ImitateClientManager;
import com.kuilunfuzhe.monvhua.event.tag_pitch;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import java.util.UUID;

public class ImitateHudOverlay {

    public static void register() {
        HudRenderCallback.EVENT.register((context, tickCounter) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null) return;

            UUID uuid = client.player.getUUID();

            drawCooldownStatus(context, uuid);

            if (!ImitateClientManager.isImitating(uuid)) return;

            String roleName = ImitateClientManager.getImitateName(uuid);
            if (roleName == null) return;

            int remainingTime = ImitateClientManager.getRemainingTime(uuid);

            drawImitateStatus(context, roleName, remainingTime);
        });
    }

    private static void drawCooldownStatus(GuiGraphics context, UUID uuid) {
        Minecraft client = Minecraft.getInstance();
        int screenWidth = client.getWindow().getGuiScaledWidth();
        int screenHeight = client.getWindow().getGuiScaledHeight();

        int switchCooldown = ImitateClientManager.getSwitchCooldownRemaining(uuid);
        int soundWaveCooldown = ImitateClientManager.getSoundWaveCooldownRemaining(uuid);

        int y = screenHeight - 60;

        if (switchCooldown > 0) {
            MutableComponent switchText = Component.literal("模仿冷却: ")
                    .withStyle(ChatFormatting.RED)
                    .append(Component.literal(switchCooldown + "秒").withStyle(ChatFormatting.YELLOW));
            int textWidth = client.font.width(switchText);
            context.drawString(client.font, switchText, screenWidth / 2 - textWidth / 2, y, 0xFFFFFF, true);
            y += 12;
        }

        if (soundWaveCooldown > 0) {
            MutableComponent soundWaveText = Component.literal("声波震荡冷却: ")
                    .withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(soundWaveCooldown + "秒").withStyle(ChatFormatting.YELLOW));
            int textWidth = client.font.width(soundWaveText);
            context.drawString(client.font, soundWaveText, screenWidth / 2 - textWidth / 2, y, 0xFFFFFF, true);
        }
    }

    private static void drawImitateStatus(GuiGraphics context, String roleName, int remainingTime) {
        Minecraft client = Minecraft.getInstance();
        int screenWidth = client.getWindow().getGuiScaledWidth();
        int screenHeight = client.getWindow().getGuiScaledHeight();

        int x = screenWidth / 2;
        int y = screenHeight - 80;

        MutableComponent statusText = Component.literal("正在模仿 ")
                .withStyle(ChatFormatting.GRAY)
                .append(getColoredRoleName(roleName))
                .append(Component.literal(" 中").withStyle(ChatFormatting.GRAY));

        if (remainingTime > 0) {
            statusText = statusText.append(Component.literal(" (" + remainingTime + "秒)").withStyle(ChatFormatting.YELLOW));
        }

        int textWidth = client.font.width(statusText);
        context.drawString(client.font, statusText, x - textWidth / 2, y, 0xFFFFFF, true);
    }

    private static Component getColoredRoleName(String roleName) {
        return tag_pitch.coloredNameForName(roleName);
    }
}
