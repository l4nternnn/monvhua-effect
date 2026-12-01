package com.kuilunfuzhe.monvhua.gui.evil_eyes;

import com.kuilunfuzhe.monvhua.network.general_stage.GeneralStagePackets.GlobalConfigS2C;
import com.kuilunfuzhe.monvhua.network.general_stage.GeneralStagePackets.RequestGlobalConfigC2S;
import com.kuilunfuzhe.monvhua.network.general_stage.GeneralStagePackets.UpdateGlobalConfigC2S;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 千里眼全局阶段配置编辑界面。
 * 左侧7个阶段按钮，右侧编辑选中阶段的各项参数（使用次数、标记数、触发区间等）。
 * 支持鼠标滚轮快速切换阶段。
 */
public class GlobalConfigScreen extends Screen {
    /** 千里眼共7个阶段 */
    private static final int STAGES = 7;
    private int currentStage = 1;
    private EditBox dailyField, marksField, minScoreField, maxScoreField, uiDrainField, watchDrainField, regenField, markExpireField;
    /** 以下两个字段为后续扩展预留（鹦鹉相关功能） */
    private EditBox parrotDailyField;
    private Button saveButton;
    private int panelWidth, panelHeight, panelX, panelY;
    private int leftWidth, rightWidth;

    private GlobalConfigS2C.StageConfig[] configs = new GlobalConfigS2C.StageConfig[STAGES + 1];

    public GlobalConfigScreen() {
        super(Component.literal("全局阶段配置"));
        ClientPlayNetworking.send(new RequestGlobalConfigC2S());
    }

    /**
     * 接收服务器下发的全局配置数据并刷新当前阶段UI。
     */
    public void receiveConfigs(GlobalConfigS2C.StageConfig[] configs) {
        for (int i = 0; i < configs.length && i < STAGES; i++) {
            this.configs[i + 1] = configs[i];
        }
        loadStageUI();
    }

    @Override
    protected void init() {
        super.init();
        int sw = this.minecraft.getWindow().getGuiScaledWidth();
        int sh = this.minecraft.getWindow().getGuiScaledHeight();
        // 面板占屏幕宽度一半，16:9比例
        panelWidth = sw / 2;
        panelHeight = (int)(panelWidth * 9f / 16f);
        panelX = (sw - panelWidth) / 2;
        panelY = (sh - panelHeight) / 2;
        // 左侧阶段按钮占1/5宽度，右侧为配置编辑区
        leftWidth = panelWidth / 5;
        rightWidth = panelWidth - leftWidth - 10;  // 10px 分隔间距

        // 左侧阶段按钮
        for (int i = 1; i <= STAGES; i++) {
            int stage = i;
            Button btn = Button.builder(Component.literal("阶段 " + i), button -> {
                currentStage = stage;
                loadStageUI();
            }).bounds(panelX + 5, panelY + 10 + (i-1)*25, leftWidth - 10, 20).build();
            addRenderableWidget(btn);
        }

        // 右侧配置区域
        int rightX = panelX + leftWidth + 5;
        int rowY = panelY + 10;
        int rowHeight = 22;
        int labelWidth = 100;
        int inputWidth = 60;

        // 原有字段
        addRenderableWidget(new StringWidget(rightX, rowY + 4, labelWidth, 9, Component.literal("每日可使用次数:"), font));
        dailyField = new EditBox(font, rightX + labelWidth, rowY, inputWidth, 18, Component.empty());
        dailyField.setMaxLength(3);
        dailyField.setTooltip(Tooltip.create(Component.literal("该阶段每天最多可标记的次数")));
        addRenderableWidget(dailyField);

        addRenderableWidget(new StringWidget(rightX, rowY + rowHeight + 4, labelWidth, 9, Component.literal("最大标记数量:"), font));
        marksField = new EditBox(font, rightX + labelWidth, rowY + rowHeight, inputWidth, 18, Component.empty());
        marksField.setMaxLength(3);
        marksField.setTooltip(Tooltip.create(Component.literal("同时存在的最大标记实体数")));
        addRenderableWidget(marksField);

        addRenderableWidget(new StringWidget(rightX, rowY + 2*rowHeight + 4, labelWidth, 9, Component.literal("触发区间(下限):"), font));
        minScoreField = new EditBox(font, rightX + labelWidth, rowY + 2*rowHeight, inputWidth, 18, Component.empty());
        minScoreField.setMaxLength(3);
        minScoreField.setTooltip(Tooltip.create(Component.literal("达到此分数（含）进入该阶段")));
        addRenderableWidget(minScoreField);

        addRenderableWidget(new StringWidget(rightX, rowY + 3*rowHeight + 4, labelWidth, 9, Component.literal("触发区间(上限):"), font));
        maxScoreField = new EditBox(font, rightX + labelWidth, rowY + 3*rowHeight, inputWidth, 18, Component.empty());
        maxScoreField.setMaxLength(3);
        maxScoreField.setTooltip(Tooltip.create(Component.literal("分数不超过此值（含）时处于该阶段")));
        addRenderableWidget(maxScoreField);

        addRenderableWidget(new StringWidget(rightX, rowY + 4*rowHeight + 4, labelWidth, 9, Component.literal("\u754c\u9762\u6d88\u8017(/s):"), font));
        uiDrainField = new EditBox(font, rightX + labelWidth, rowY + 4*rowHeight, inputWidth, 18, Component.empty());
        uiDrainField.setMaxLength(8);
        addRenderableWidget(uiDrainField);

        addRenderableWidget(new StringWidget(rightX, rowY + 5*rowHeight + 4, labelWidth, 9, Component.literal("\u89c2\u770b\u6d88\u8017(/s):"), font));
        watchDrainField = new EditBox(font, rightX + labelWidth, rowY + 5*rowHeight, inputWidth, 18, Component.empty());
        watchDrainField.setMaxLength(8);
        addRenderableWidget(watchDrainField);

        addRenderableWidget(new StringWidget(rightX, rowY + 6*rowHeight + 4, labelWidth, 9, Component.literal("\u6062\u590d\u901f\u7387(/s):"), font));
        regenField = new EditBox(font, rightX + labelWidth, rowY + 6*rowHeight, inputWidth, 18, Component.empty());
        regenField.setMaxLength(8);
        addRenderableWidget(regenField);

        addRenderableWidget(new StringWidget(rightX, rowY + 7*rowHeight + 4, labelWidth, 9, Component.literal("标记持续时间(s):"), font));
        markExpireField = new EditBox(font, rightX + labelWidth, rowY + 7*rowHeight, inputWidth, 18, Component.empty());
        markExpireField.setMaxLength(4);
        addRenderableWidget(markExpireField);

        addRenderableWidget(new StringWidget(rightX, rowY + 8*rowHeight + 4, labelWidth, 9, Component.literal("\u6bcf\u65e5\u951a\u70b9\u653e\u7f6e:"), font));
        parrotDailyField = new EditBox(font, rightX + labelWidth, rowY + 8*rowHeight, inputWidth, 18, Component.empty());
        parrotDailyField.setMaxLength(3);
        addRenderableWidget(parrotDailyField);



        saveButton = Button.builder(Component.literal("保存"), btn -> saveConfig())
                .bounds(rightX, rowY + 9*rowHeight + 10, 80, 20)
                .build();
        addRenderableWidget(saveButton);
    }

    private void loadStageUI() {
        if (configs[currentStage] == null) return;
        dailyField.setValue(String.valueOf(configs[currentStage].dailyLimit()));
        marksField.setValue(String.valueOf(configs[currentStage].maxMarks()));
        minScoreField.setValue(String.valueOf(configs[currentStage].minScore()));
        maxScoreField.setValue(String.valueOf(configs[currentStage].maxScore()));
        // Energy rates are persisted by the global clairvoyance config.
        uiDrainField.setValue(String.valueOf(configs[currentStage].uiDrainRate()));
        watchDrainField.setValue(String.valueOf(configs[currentStage].watchDrainRate()));
        regenField.setValue(String.valueOf(configs[currentStage].regenRate()));
        markExpireField.setValue(String.valueOf(configs[currentStage].markExpireSeconds()));
        parrotDailyField.setValue(String.valueOf(configs[currentStage].parrotDailyLimit()));
    }

    private void saveConfig() {
        try {
            int daily = Integer.parseInt(dailyField.getValue().trim());
            int marks = Integer.parseInt(marksField.getValue().trim());
            int minScore = Integer.parseInt(minScoreField.getValue().trim());
            int maxScore = Integer.parseInt(maxScoreField.getValue().trim());
            double uiDrain = Double.parseDouble(uiDrainField.getValue().trim());
            double watchDrain = Double.parseDouble(watchDrainField.getValue().trim());
            double regen = Double.parseDouble(regenField.getValue().trim());
            int watchTicks = configs[currentStage] != null ? configs[currentStage].watchRequiredTicks() : 40;
            int markExpireSeconds = Integer.parseInt(markExpireField.getValue().trim());
            int parrotDaily = Integer.parseInt(parrotDailyField.getValue().trim());
            int maxActive = configs[currentStage] != null ? configs[currentStage].maxActiveParrots() : 1;

            ClientPlayNetworking.send(new UpdateGlobalConfigC2S(currentStage, daily, marks, minScore, maxScore, watchTicks, markExpireSeconds, parrotDaily, maxActive,
                    uiDrain, watchDrain, regen));

            if (minecraft != null && minecraft.player != null)
                minecraft.player.displayClientMessage(Component.literal("§a配置已提交"), true);
        } catch (NumberFormatException e) {
            if (minecraft != null && minecraft.player != null)
                minecraft.player.displayClientMessage(Component.literal("§c请输入有效数字"), true);
        }
    }

    /**
     * 鼠标滚轮切换阶段：向上滚 = 上一阶段，向下滚 = 下一阶段。
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int delta = (int)Math.signum(verticalAmount);
        int newStage = currentStage - delta;
        if (newStage >= 1 && newStage <= STAGES) {
            currentStage = newStage;
            loadStageUI();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        // 半透明黑色遮罩
        context.fill(0, 0, width, height, 0xAA000000);
        // 面板外边框
        context.fill(panelX - 1, panelY - 1, panelX + panelWidth + 1, panelY + panelHeight + 1, 0xFF444444);
        // 左右分栏分隔线
        context.fill(panelX + leftWidth, panelY, panelX + leftWidth + 1, panelY + panelHeight, 0xFF444444);
        // 左侧阶段列表背景和右侧配置区背景
        context.fill(panelX, panelY, panelX + leftWidth, panelY + panelHeight, 0xAA222222);
        context.fill(panelX + leftWidth + 1, panelY, panelX + panelWidth, panelY + panelHeight, 0xAA222222);
        context.drawString(font, Component.literal("当前编辑: 阶段 " + currentStage), panelX + leftWidth + 5, panelY + 5, 0xFFFFFF, false);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
