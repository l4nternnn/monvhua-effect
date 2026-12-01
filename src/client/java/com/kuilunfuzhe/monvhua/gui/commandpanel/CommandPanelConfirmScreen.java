package com.kuilunfuzhe.monvhua.gui.commandpanel;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class CommandPanelConfirmScreen extends Screen {
    private final Screen parent;
    private final Component message;
    private final Runnable confirmed;

    CommandPanelConfirmScreen(Screen parent, Component title, Component message, Runnable confirmed) {
        super(title);
        this.parent = parent;
        this.message = message;
        this.confirmed = confirmed;
    }

    @Override
    protected void init() {
        int y = height / 2 + 18;
        addRenderableWidget(Button.builder(Component.literal("确认删除"), button -> {
            confirmed.run();
            if (minecraft != null && minecraft.screen == this) minecraft.setScreen(parent);
        }).bounds(width / 2 - 105, y, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("取消"), button -> onClose())
                .bounds(width / 2 + 5, y, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xCC101014);
        context.drawCenteredString(font, title, width / 2, height / 2 - 24, 0xFFFFFFFF);
        context.drawCenteredString(font, message, width / 2, height / 2, 0xFFFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
