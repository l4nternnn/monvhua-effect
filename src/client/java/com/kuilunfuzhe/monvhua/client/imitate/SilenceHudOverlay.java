package com.kuilunfuzhe.monvhua.client.imitate;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.UUID;

public class SilenceHudOverlay {

    private static final Minecraft client = Minecraft.getInstance();

    public static void register() {
        HudRenderCallback.EVENT.register(SilenceHudOverlay::render);
    }

    public static void render(GuiGraphics context, DeltaTracker tickCounter) {
        if (client.player == null) return;

        UUID playerUUID = client.player.getUUID();
        if (!SilenceClientManager.isPlayerSilenced(playerUUID)) return;

        int remainingSeconds = SilenceClientManager.getRemainingSeconds(playerUUID);
        if (remainingSeconds <= 0) return;

        int screenWidth = context.guiWidth();
        int screenHeight = context.guiHeight();

        Component message = Component.literal("你似乎什么都听不见了")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);

        int textWidth = client.font.width(message);
        int x = (screenWidth - textWidth) / 2;
        int y = screenHeight - 70;

        context.drawString(client.font, message, x, y, 0xFFFFFF);
    }
}