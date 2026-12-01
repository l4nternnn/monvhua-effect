package com.kuilunfuzhe.monvhua.gui.stage;

import com.kuilunfuzhe.monvhua.network.general_stage.GeneralStagePackets.GlobalConfigS2C;
import com.kuilunfuzhe.monvhua.network.general_stage.GeneralStagePackets.UpdateGlobalConfigC2S;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

public class general_stage {
    public static final int STAGES = 7;
    private static final String[] RANGE_LABELS = {
            "\u89e6\u53d1\u533a\u95f4(\u4e0b\u9650):",
            "\u89e6\u53d1\u533a\u95f4(\u4e0a\u9650):"
    };

    private final GlobalConfigS2C.StageConfig[] configs;
    private final List<Button> stageButtons = new ArrayList<>();
    private final List<StringWidget> labels = new ArrayList<>();
    private int currentStage = 1;
    private EditBox minField;
    private EditBox maxField;
    private Button saveButton;

    public general_stage(GlobalConfigS2C.StageConfig[] configs) {
        this.configs = configs;
    }

    public void build(WidgetAdder adder, Font textRenderer, int panelX, int panelY, int leftWidth, IntUnaryOperator stageButtonY) {
        int leftX = panelX + 5;
        for (int i = 1; i <= STAGES; i++) {
            int stage = i;
            Button button = Button.builder(Component.literal("\u9636\u6bb5 " + i), ignored -> {
                currentStage = stage;
                load();
            }).bounds(leftX, stageButtonY.applyAsInt(i), leftWidth - 10, 20).build();
            adder.add(button);
            stageButtons.add(button);
        }

        int rightX = panelX + leftWidth + 5;
        int rowY = panelY + 10;
        int rowHeight = 22;
        int labelWidth = 100;
        int inputWidth = 60;

        for (int i = 0; i < RANGE_LABELS.length; i++) {
            StringWidget label = new StringWidget(rightX, rowY + i * rowHeight + 4, labelWidth, 9, Component.literal(RANGE_LABELS[i]), textRenderer);
            adder.add(label);
            labels.add(label);
        }

        minField = createField(adder, textRenderer, rightX + labelWidth, rowY, inputWidth);
        maxField = createField(adder, textRenderer, rightX + labelWidth, rowY + rowHeight, inputWidth);

        saveButton = Button.builder(Component.literal("\u4fdd\u5b58"), ignored -> save(Minecraft.getInstance()))
                .bounds(rightX, rowY + 2 * rowHeight + 10, 80, 20).build();
        adder.add(saveButton);
    }

    public void setVisible(boolean visible) {
        for (Button button : stageButtons) button.visible = visible;
        for (StringWidget label : labels) label.visible = visible;
        if (minField != null) minField.visible = visible;
        if (maxField != null) maxField.visible = visible;
        if (saveButton != null) saveButton.visible = visible;
    }

    public void load() {
        if (minField == null || maxField == null) return;
        GlobalConfigS2C.StageConfig config = configs[currentStage];
        if (config == null) {
            minField.setValue("0");
            maxField.setValue("5");
            return;
        }
        minField.setValue(String.valueOf(config.minScore()));
        maxField.setValue(String.valueOf(config.maxScore()));
    }

    public void save(Minecraft client) {
        if (minField == null || maxField == null) return;
        try {
            int minScore = Integer.parseInt(minField.getValue().trim());
            int maxScore = Integer.parseInt(maxField.getValue().trim());
            GlobalConfigS2C.StageConfig updated = withScoreRange(configs[currentStage], minScore, maxScore);
            configs[currentStage] = updated;
            sendUpdate(currentStage, updated);

            if (client != null && client.player != null) {
                client.player.displayClientMessage(Component.literal("\u00a7e\u9636\u6bb5 " + currentStage + " \u533a\u95f4\u914d\u7f6e\u5df2\u63d0\u4ea4"), true);
            }
        } catch (NumberFormatException e) {
            if (client != null && client.player != null) {
                client.player.displayClientMessage(Component.literal("\u00a7c\u8bf7\u8f93\u5165\u6709\u6548\u7684\u6574\u6570\u6570\u5b57"), true);
            }
        }
    }

    public void renderHeader(GuiGraphics context, Font textRenderer, int panelX, int panelY, int leftWidth) {
        context.drawString(textRenderer, "\u9636\u6bb5\u533a\u95f4\u914d\u7f6e", panelX + 5, panelY + 5, 0xFFFFFF, false);
        context.drawString(textRenderer, "\u5f53\u524d\u7f16\u8f91: \u9636\u6bb5 " + currentStage, panelX + leftWidth + 5, panelY + 5, 0xFFFFFF, false);
    }

    private static EditBox createField(WidgetAdder adder, Font textRenderer, int x, int y, int width) {
        EditBox field = new EditBox(textRenderer, x, y, width, 18, Component.empty());
        field.setMaxLength(6);
        adder.add(field);
        return field;
    }

    public static GlobalConfigS2C.StageConfig withScoreRange(GlobalConfigS2C.StageConfig existing, int minScore, int maxScore) {
        int daily = existing != null ? existing.dailyLimit() : 10;
        int marks = existing != null ? existing.maxMarks() : 3;
        int watchTicks = existing != null ? existing.watchRequiredTicks() : 40;
        int markExpireSeconds = existing != null ? existing.markExpireSeconds() : 20;
        int parrotDaily = existing != null ? existing.parrotDailyLimit() : 5;
        int maxActive = existing != null ? existing.maxActiveParrots() : 1;
        double uiDrain = existing != null ? existing.uiDrainRate() : 1.0D;
        double watchDrain = existing != null ? existing.watchDrainRate() : 8.0D;
        double regen = existing != null ? existing.regenRate() : 2.0D;

        return new GlobalConfigS2C.StageConfig(
                daily, marks, minScore, maxScore, watchTicks, markExpireSeconds, parrotDaily, maxActive, uiDrain, watchDrain, regen
        );
    }

    public static UpdateGlobalConfigC2S toUpdatePacket(int stage, GlobalConfigS2C.StageConfig config) {
        return new UpdateGlobalConfigC2S(
                stage,
                config.dailyLimit(),
                config.maxMarks(),
                config.minScore(),
                config.maxScore(),
                config.watchRequiredTicks(),
                config.markExpireSeconds(),
                config.parrotDailyLimit(),
                config.maxActiveParrots(),
                config.uiDrainRate(),
                config.watchDrainRate(),
                config.regenRate()
        );
    }

    public static void sendUpdate(int stage, GlobalConfigS2C.StageConfig config) {
        ClientPlayNetworking.send(toUpdatePacket(stage, config));
    }

    @FunctionalInterface
    public interface WidgetAdder {
        void add(AbstractWidget widget);
    }
}
