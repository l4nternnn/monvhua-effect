package com.kuilunfuzhe.monvhua.gui.imitate;

import com.kuilunfuzhe.monvhua.event.tag_pitch;
import com.kuilunfuzhe.monvhua.network.imitate.RequestSilenceTargetsC2SPacket;
import com.kuilunfuzhe.monvhua.network.imitate.SilencePacket;
import com.kuilunfuzhe.monvhua.network.imitate.SilenceTargetsS2CPacket;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class SilenceTargetScreen extends Screen {

    private static final Logger LOGGER = LoggerFactory.getLogger("Monvhua/SilenceTarget");

    private static final int BUTTON_WIDTH = 150;
    private static final int BUTTON_HEIGHT = 22;
    private static final int BUTTON_SPACING = 4;
    private static final int HEADER_HEIGHT = 30;
    private static final int FOOTER_HEIGHT = 50;
    private static final int PADDING = 10;
    private static final int MAX_ROWS = 8;

    private int panelWidth;
    private int panelHeight;
    private int panelX;
    private int panelY;
    private final List<PlayerInfo> nearbyPlayers = new ArrayList<>();
    private final double radius;
    private boolean loadedTargets;

    public SilenceTargetScreen(double radius) {
        super(Component.literal("屏蔽声音"));
        this.radius = radius;
    }

    private static class PlayerInfo {
        final UUID uuid;
        final Component name;
        final String sortName;
        final double distance;

        PlayerInfo(UUID uuid, Component name, String sortName, double distance) {
            this.uuid = uuid;
            this.name = name;
            this.sortName = sortName;
            this.distance = distance;
        }
    }

    @Override
    protected void init() {
        super.init();
        requestTargets();
        rebuildTargetWidgets();
    }

    public void receiveTargets(SilenceTargetsS2CPacket packet) {
        nearbyPlayers.clear();
        if (minecraft != null && minecraft.player != null && minecraft.level != null) {
            UUID myUuid = minecraft.player.getUUID();
            LOGGER.info("检测周围玩家，半径: {}", radius);
            for (Player player : minecraft.level.players()) {
                if (!player.getUUID().equals(myUuid)) {
                    double distance = minecraft.player.distanceTo(player);
                    LOGGER.info("发现玩家: {}, 距离: {}", player.getName().getString(), distance);
                    if (distance <= radius) {
                        nearbyPlayers.add(new PlayerInfo(player.getUUID(), player.getName(), player.getName().getString(), distance));
                        LOGGER.info("玩家 {} 在范围内，添加到列表", player.getName().getString());
                    }
                }
            }
            nearbyPlayers.sort(Comparator.comparingDouble(p -> p.distance));
            LOGGER.info("共发现 {} 个可静音的玩家", nearbyPlayers.size());
        } else {
            LOGGER.warn("无法获取客户端世界或玩家");
        }
        loadedTargets = true;
        rebuildTargetWidgets();
    }

    private void requestTargets() {
        if (minecraft != null && minecraft.player != null) {
            ClientPlayNetworking.send(new RequestSilenceTargetsC2SPacket(radius));
        }
    }

    private void rebuildTargetWidgets() {
        clearWidgets();

        int totalButtons = nearbyPlayers.size();
        int rows = Math.min(totalButtons, MAX_ROWS);

        panelWidth = BUTTON_WIDTH + PADDING * 2;
        panelHeight = HEADER_HEIGHT + rows * (BUTTON_HEIGHT + BUTTON_SPACING) - BUTTON_SPACING + FOOTER_HEIGHT + PADDING * 2;

        int sw = this.minecraft.getWindow().getGuiScaledWidth();
        int sh = this.minecraft.getWindow().getGuiScaledHeight();
        panelX = (sw - panelWidth) / 2;
        panelY = (sh - panelHeight) / 2;

        StringWidget titleWidget = new StringWidget(
                panelX, panelY + 5, panelWidth, 20,
                Component.literal("§c✦ 选择静音目标 §r✦"), font
        );
        titleWidget.alignCenter();
        addRenderableWidget(titleWidget);

        int startX = panelX + PADDING;
        int startY = panelY + HEADER_HEIGHT;

        for (int i = 0; i < Math.min(nearbyPlayers.size(), MAX_ROWS); i++) {
            PlayerInfo info = nearbyPlayers.get(i);
            int y = startY + i * (BUTTON_HEIGHT + BUTTON_SPACING);

            Component displayText = Component.empty()
                    .append(info.name)
                    .append(Component.literal(" (" + String.format("%.1f", info.distance) + "m)").withStyle(ChatFormatting.GRAY));
            Button playerBtn = Button.builder(displayText, button -> {
                        ClientPlayNetworking.send(new SilencePacket(info.uuid));
                        if (minecraft != null) {
                            minecraft.setScreen(null);
                        }
                    })
                    .bounds(startX, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            addRenderableWidget(playerBtn);
        }

        int footerY = startY + rows * (BUTTON_HEIGHT + BUTTON_SPACING) + 10;
        int cancelButtonX = panelX + (panelWidth - BUTTON_WIDTH) / 2;

        Button cancelBtn = Button.builder(Component.literal("§c✖ 取消"), button -> {
                    if (minecraft != null) {
                        minecraft.setScreen(null);
                    }
                })
                .bounds(cancelButtonX, footerY, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build();
        addRenderableWidget(cancelBtn);
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xCC000000);

        context.fill(panelX - 2, panelY - 2, panelX + panelWidth + 2, panelY + panelHeight + 2, 0xFF555555);
        context.fill(panelX - 1, panelY - 1, panelX + panelWidth + 1, panelY + panelHeight + 1, 0xFF333333);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xF0222222);

        context.renderOutline(panelX, panelY, panelWidth, panelHeight, 0xFF888888);

        context.fill(panelX, panelY, panelX + panelWidth, panelY + HEADER_HEIGHT - 5, 0xFF663333);

        if (nearbyPlayers.isEmpty()) {
            Component message = loadedTargets
                    ? Component.literal("§e附近没有可静音的玩家").withStyle(ChatFormatting.YELLOW)
                    : Component.literal("§7正在获取目标...").withStyle(ChatFormatting.GRAY);
            int textWidth = font.width(message);
            int textX = panelX + (panelWidth - textWidth) / 2;
            int textY = panelY + HEADER_HEIGHT + 20;
            context.drawString(font, message, textX, textY, 0xFFFFFF);
        }

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
