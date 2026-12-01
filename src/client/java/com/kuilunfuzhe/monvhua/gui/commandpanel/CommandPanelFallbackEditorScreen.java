package com.kuilunfuzhe.monvhua.gui.commandpanel;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class CommandPanelFallbackEditorScreen extends Screen {
    private final Screen parent;
    private final String initialCommand;
    private final Consumer<String> saved;
    private MultiLineEditBox editor;

    CommandPanelFallbackEditorScreen(Screen parent, String initialCommand, Consumer<String> saved) {
        super(Component.literal("编辑指令"));
        this.parent = parent;
        this.initialCommand = initialCommand;
        this.saved = saved;
    }

    @Override
    protected void init() {
        int margin = 22;
        int top = 42;
        int bottom = height - 42;
        editor = MultiLineEditBox.builder()
                .setX(margin).setY(top)
                .setPlaceholder(Component.literal("输入指令"))
                .build(font, width - margin * 2, bottom - top, Component.literal("控制台命令"));
        editor.setCharacterLimit(32767);
        editor.setLineLimit(Integer.MAX_VALUE);
        editor.setValue(initialCommand);
        addRenderableWidget(editor);
        addRenderableWidget(Button.builder(Component.literal("完成"), button -> {
            saved.accept(editor.getValue());
            if (minecraft != null) minecraft.setScreen(parent);
        }).bounds(width / 2 - 104, height - 30, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("取消"), button -> onClose())
                .bounds(width / 2 + 4, height - 30, 100, 20).build());
        setInitialFocus(editor);
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xCC101014);
        context.drawCenteredString(font, title, width / 2, 16, 0xFFFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }
}
