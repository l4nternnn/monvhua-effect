package com.kuilunfuzhe.monvhua.gui.imitate;

import com.kuilunfuzhe.monvhua.features.witchcraft.WitchStage;
import com.kuilunfuzhe.monvhua.client.imitate.AreaImitateClientManager;
import com.kuilunfuzhe.monvhua.client.imitate.AreaSelectClientManager;
import com.kuilunfuzhe.monvhua.client.imitate.ImitateClientManager;
import com.kuilunfuzhe.monvhua.features.imitate.ImitateManager;
import com.kuilunfuzhe.monvhua.item.config.ImitateConfig;
import com.kuilunfuzhe.monvhua.network.imitate.ImitateSelectPacket;
import com.kuilunfuzhe.monvhua.network.imitate.SoundWavePacket;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ImitateScreen extends Screen {

    private static final int BUTTON_WIDTH = 100;
    private static final int BUTTON_HEIGHT = 22;
    private static final int BUTTON_SPACING = 4;
    private static final int COLUMNS = 5;
    private static final int HEADER_HEIGHT = 30;
    private static final int FOOTER_HEIGHT = 50;
    private static final int PADDING = 10;
    private static final int DEFAULT_SOUND_WAVE_THRESHOLD = 60;
    private static final int DEFAULT_SILENCE_THRESHOLD = 70;
    private static final int DEFAULT_AREA_SELECT_THRESHOLD = 30;

    private int panelWidth;
    private int panelHeight;
    private int panelX;
    private int panelY;
    private final int witchScore;
    private final int soundWaveThreshold;
    private final int silenceThreshold;
    private final int areaSelectThreshold;

    public ImitateScreen(int witchScore) {
        super(Component.literal("模仿"));
        this.witchScore = witchScore;
        ImitateConfig config = ImitateConfig.getInstance();
        this.soundWaveThreshold = config != null ? config.getSoundWaveUnlockThreshold() : DEFAULT_SOUND_WAVE_THRESHOLD;
        this.silenceThreshold = config != null ? config.getSilenceUnlockThreshold() : DEFAULT_SILENCE_THRESHOLD;
        this.areaSelectThreshold = config != null ? config.getAreaSelectUnlockThreshold() : DEFAULT_AREA_SELECT_THRESHOLD;
    }

    @Override
    protected void init() {
        super.init();

        int totalButtons = ImitateManager.ROLES.length;
        int rows = (int) Math.ceil((double) totalButtons / COLUMNS);

        int extraFooterHeight = 90;

        panelWidth = COLUMNS * (BUTTON_WIDTH + BUTTON_SPACING) - BUTTON_SPACING + PADDING * 2;
        panelHeight = HEADER_HEIGHT + rows * (BUTTON_HEIGHT + BUTTON_SPACING) - BUTTON_SPACING + FOOTER_HEIGHT + PADDING * 2 + extraFooterHeight;

        int sw = this.minecraft.getWindow().getGuiScaledWidth();
        int sh = this.minecraft.getWindow().getGuiScaledHeight();
        panelX = (sw - panelWidth) / 2;
        panelY = (sh - panelHeight) / 2;

        StringWidget titleWidget = new StringWidget(
                panelX, panelY + 5, panelWidth, 20,
                Component.literal("§d✦ 选择模仿角色 §r✦"), font
        );
        titleWidget.alignCenter();
        addRenderableWidget(titleWidget);

        int startX = panelX + PADDING;
        int startY = panelY + HEADER_HEIGHT;

        int col = 0;
        int row = 0;
        for (String role : ImitateManager.ROLES) {
            int x = startX + col * (BUTTON_WIDTH + BUTTON_SPACING);
            int y = startY + row * (BUTTON_HEIGHT + BUTTON_SPACING);

            Component coloredRoleName = ImitateManager.getColoredRoleName(role);
            Button roleBtn = Button.builder(coloredRoleName, button -> {
                        if (minecraft != null && minecraft.player != null) {
                            int cooldownRemaining = ImitateClientManager.getSwitchCooldownRemaining(minecraft.player.getUUID());
                            if (cooldownRemaining > 0) {
                                minecraft.player.displayClientMessage(Component.literal("§c魔法还在冷却中: ").append(Component.literal(cooldownRemaining + "秒").withStyle(ChatFormatting.RED)), true);
                                return;
                            }
                        }
                        ClientPlayNetworking.send(new ImitateSelectPacket(role));
                        if (minecraft != null) {
                            minecraft.setScreen(null);
                        }
                    })
                    .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            addRenderableWidget(roleBtn);

            col++;
            if (col >= COLUMNS) {
                col = 0;
                row++;
            }
        }

        int footerY = startY + rows * (BUTTON_HEIGHT + BUTTON_SPACING) + 10;
        int buttonWidth = 100;
        int spacing = 20;
        int totalWidth = buttonWidth * 2 + spacing;
        int footerStartX = panelX + (panelWidth - totalWidth) / 2;

        Button resetBtn = Button.builder(Component.literal("§e⟳ 重置模仿"), button -> {
                    ClientPlayNetworking.send(new ImitateSelectPacket("reset"));
                    if (minecraft != null) {
                        minecraft.setScreen(null);
                    }
                })
                .bounds(footerStartX, footerY, buttonWidth, BUTTON_HEIGHT)
                .build();
        addRenderableWidget(resetBtn);

        Button cancelBtn = Button.builder(Component.literal("§c✖ 取消模仿"), button -> {
                    AreaImitateClientManager.clearAreaImitate();
                    ClientPlayNetworking.send(new ImitateSelectPacket("cancel"));
                    if (minecraft != null) {
                        minecraft.setScreen(null);
                    }
                })
                .bounds(footerStartX + buttonWidth + spacing, footerY, buttonWidth, BUTTON_HEIGHT)
                .build();
        addRenderableWidget(cancelBtn);

        int soundWaveY = footerY + BUTTON_HEIGHT + 10;
        int soundWaveWidth = 220;
        int soundWaveX = panelX + (panelWidth - soundWaveWidth) / 2;

        boolean canUseSoundWave = witchScore >= soundWaveThreshold;
        Component soundWaveText = canUseSoundWave
                ? Component.literal("§b♪ 声音震荡 §r♪")
                : Component.literal("§7♪ 声音震荡 (需魔女化" + soundWaveThreshold + ") §r♪");
        Button soundWaveBtn = Button.builder(soundWaveText, button -> {
                    if (!canUseSoundWave) {
                        if (minecraft != null && minecraft.player != null) {
                            minecraft.player.displayClientMessage(Component.literal("§c魔女化不足，需要达到 " + soundWaveThreshold + " 才能使用声音震荡"), true);
                        }
                        return;
                    }
                    ClientPlayNetworking.send(new SoundWavePacket());
                    if (minecraft != null) {
                        minecraft.setScreen(null);
                    }
                })
                .bounds(soundWaveX, soundWaveY, soundWaveWidth, BUTTON_HEIGHT)
                .build();
        addRenderableWidget(soundWaveBtn);

        int silenceY = footerY + BUTTON_HEIGHT + 10 + BUTTON_HEIGHT + 10;
        int silenceWidth = 220;
        int silenceX = panelX + (panelWidth - silenceWidth) / 2;

        boolean canUseSilence = witchScore >= silenceThreshold;
        Component silenceText = canUseSilence
                ? Component.literal("§c🔇 屏蔽声音 §r🔇")
                : Component.literal("§7🔇 屏蔽声音 (需魔女化" + silenceThreshold + ") §r🔇");
        Button silenceBtn = Button.builder(silenceText, button -> {
                    if (!canUseSilence) {
                        if (minecraft != null && minecraft.player != null) {
                            minecraft.player.displayClientMessage(Component.literal("§c魔女化不足，需要达到 " + silenceThreshold + " 才能使用屏蔽声音"), true);
                        }
                        return;
                    }
                    if (minecraft != null && minecraft.player != null) {
                        try {
                            int stage = WitchStage.fromScore(witchScore).ordinal() + 1;
                            ImitateConfig config = ImitateConfig.getInstance();
                            double radius = config != null ? config.getSilenceRadius(stage) : 10.0;
                            minecraft.setScreen(new SilenceTargetScreen(radius));
                        } catch (Exception e) {
                            minecraft.setScreen(new SilenceTargetScreen(10.0));
                        }
                    }
                })
                .bounds(silenceX, silenceY, silenceWidth, BUTTON_HEIGHT)
                .build();
        addRenderableWidget(silenceBtn);

        int areaSelectY = silenceY + BUTTON_HEIGHT + 10;
        int areaSelectWidth = 220;
        int areaSelectX = panelX + (panelWidth - areaSelectWidth) / 2;

        boolean canUseAreaSelect = witchScore >= areaSelectThreshold;
        Component areaSelectText = canUseAreaSelect
                ? Component.literal("§a◎ 区域选择模仿 §r◎")
                : Component.literal("§7◎ 区域选择模仿 (需魔女化" + areaSelectThreshold + ") §r◎");
        Button areaSelectBtn = Button.builder(areaSelectText, button -> {
                    if (!canUseAreaSelect) {
                        if (minecraft != null && minecraft.player != null) {
                            minecraft.player.displayClientMessage(Component.literal("§c魔女化不足，需要达到 " + areaSelectThreshold + " 才能使用区域选择模仿"), true);
                        }
                        return;
                    }
                    if (minecraft != null) {
                        AreaSelectClientManager.startSelecting(witchScore);
                        minecraft.setScreen(null);
                    }
                })
                .bounds(areaSelectX, areaSelectY, areaSelectWidth, BUTTON_HEIGHT)
                .build();
        addRenderableWidget(areaSelectBtn);
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xCC000000);

        context.fill(panelX - 2, panelY - 2, panelX + panelWidth + 2, panelY + panelHeight + 2, 0xFF555555);
        context.fill(panelX - 1, panelY - 1, panelX + panelWidth + 1, panelY + panelHeight + 1, 0xFF333333);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xF0222222);

        context.renderOutline(panelX, panelY, panelWidth, panelHeight, 0xFF888888);

        context.fill(panelX, panelY, panelX + panelWidth, panelY + HEADER_HEIGHT - 5, 0xFF333366);
        context.drawCenteredString(font, "§d✦ 模仿魔法 §r✦", panelX + panelWidth / 2, panelY + 8, 0xFFFFFF);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
