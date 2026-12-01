package com.kuilunfuzhe.monvhua.gui.commandpanel;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class CommandPopupEditScreen extends Screen {
    private static final int ROW_HEIGHT = 26;

    private final CommandPanelScreen parent;
    private final CommandPanelScreen.Popup popup;
    private final List<String> commands = new ArrayList<>();
    private final List<RowWidgets> rows = new ArrayList<>();
    private EditBox nameField;
    private String draftName;
    private int scrollRow;
    private int listTop;
    private int listBottom;
    private boolean draggingScrollbar;

    public CommandPopupEditScreen(CommandPanelScreen parent, CommandPanelScreen.Popup popup) {
        super(Component.literal("编辑弹窗"));
        this.parent = parent;
        this.popup = popup;
        draftName = popup.name;
        for (CommandPanelScreen.CommandLine line : popup.commands) commands.add(line.command == null ? "" : line.command);
        if (commands.isEmpty()) commands.add("");
    }

    @Override
    protected void init() {
        int contentWidth = Math.min(900, width - 48);
        int left = (width - contentWidth) / 2;
        listTop = 76;
        listBottom = height - 52;

        nameField = new EditBox(font, left, 45, contentWidth - 28, 20, Component.literal("名称"));
        nameField.setMaxLength(256);
        nameField.setValue(draftName);
        addRenderableWidget(nameField);
        addRenderableWidget(Button.builder(Component.literal("×"), button -> {
            if (minecraft != null) minecraft.setScreen(new CommandPanelConfirmScreen(this,
                    Component.literal("删除弹窗"), Component.literal("确定删除“" + popup.name + "”吗？"),
                    () -> parent.deletePopup(popup)));
        }).bounds(left + contentWidth - 24, 45, 24, 20)
                .tooltip(Tooltip.create(Component.literal("删除弹窗"))).build());

        rows.clear();
        for (int i = 0; i < commands.size(); i++) addRowWidgets(i, left, contentWidth);
        updateRows();

        addRenderableWidget(Button.builder(Component.literal("保存"), button -> saveAndClose())
                .bounds(width / 2 - 50, height - 32, 100, 20).build());
        setInitialFocus(nameField);
    }

    private void addRowWidgets(int index, int left, int contentWidth) {
        Button add = Button.builder(Component.literal("+"), button -> addCommand())
                .bounds(left, 0, 20, 20).build();
        EditBox field = new EditBox(font, left + 26, 0, contentWidth - 80, 20, Component.literal("指令 " + (index + 1)));
        field.setMaxLength(32767);
        field.setValue(commands.get(index));
        Button expand = Button.builder(Component.literal("↗"), button -> openExpandedEditor(index))
                .bounds(left + contentWidth - 48, 0, 20, 20)
                .tooltip(Tooltip.create(Component.literal("展开指令编辑器"))).build();
        Button remove = Button.builder(Component.literal("×"), button -> removeCommand(index))
                .bounds(left + contentWidth - 20, 0, 20, 20).build();
        addRenderableWidget(add);
        addRenderableWidget(field);
        addRenderableWidget(expand);
        addRenderableWidget(remove);
        rows.add(new RowWidgets(index, add, field, expand, remove));
    }

    private void captureCommands() {
        if (nameField != null) draftName = nameField.getValue();
        for (RowWidgets row : rows) commands.set(row.index, row.field.getValue());
    }

    private void addCommand() {
        captureCommands();
        commands.add("");
        scrollRow = Math.max(0, commands.size() - visibleRowCount());
        rebuildWidgets();
    }

    private void removeCommand(int index) {
        captureCommands();
        if (commands.size() == 1) commands.set(0, "");
        else commands.remove(index);
        scrollRow = Math.min(scrollRow, Math.max(0, commands.size() - visibleRowCount()));
        rebuildWidgets();
    }

    private void openExpandedEditor(int index) {
        captureCommands();
        if (minecraft != null) minecraft.setScreen(CommandPanelCommandEditor.open(this, commands.get(index), value -> commands.set(index, normalizeCommand(value))));
    }

    private int visibleRowCount() {
        return Math.max(1, (listBottom - listTop) / ROW_HEIGHT);
    }

    private void updateRows() {
        int last = commands.size() - 1;
        int visible = visibleRowCount();
        for (RowWidgets row : rows) {
            boolean shown = row.index >= scrollRow && row.index < scrollRow + visible;
            int y = listTop + (row.index - scrollRow) * ROW_HEIGHT;
            row.add.visible = shown && row.index == last;
            row.field.visible = shown;
            row.expand.visible = shown;
            row.remove.visible = shown;
            row.add.setY(y);
            row.field.setY(y);
            row.expand.setY(y);
            row.remove.setY(y);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (mouseY >= listTop && mouseY <= listBottom) {
            captureCommands();
            int max = Math.max(0, commands.size() - visibleRowCount());
            scrollRow = Math.max(0, Math.min(max, scrollRow - (int)Math.signum(vertical)));
            updateRows();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && commands.size() > visibleRowCount() && mouseX >= scrollbarX() - 3 && mouseX <= scrollbarX() + 6
                && mouseY >= listTop && mouseY <= listBottom) {
            draggingScrollbar = true;
            scrollFromMouse(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingScrollbar && button == 0) {
            scrollFromMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingScrollbar) {
            draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void scrollFromMouse(double mouseY) {
        captureCommands();
        int max = Math.max(0, commands.size() - visibleRowCount());
        double ratio = (mouseY - listTop) / Math.max(1.0, listBottom - listTop);
        scrollRow = Math.max(0, Math.min(max, (int)Math.round(ratio * max)));
        updateRows();
    }

    private int scrollbarX() {
        return nameField.getX() + nameField.getWidth() + 4;
    }

    private static String normalizeCommand(String command) {
        return command.replace('\r', ' ').replace('\n', ' ');
    }

    private void saveAndClose() {
        captureCommands();
        popup.name = nameField.getValue().isBlank() ? "Popup" : nameField.getValue();
        popup.commands.clear();
        for (String command : commands) if (!command.isBlank()) popup.commands.add(new CommandPanelScreen.CommandLine(command));
        if (popup.commands.isEmpty()) popup.commands.add(new CommandPanelScreen.CommandLine(""));
        parent.savePanel();
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xCC101014);
        context.drawCenteredString(font, title, width / 2, 20, 0xFFFFFFFF);
        context.drawString(font, Component.literal("名称"), nameField.getX(), 33, 0xFFFFFFFF);
        context.drawString(font, Component.literal("指令（从上到下，每条间隔 2 tick）"), nameField.getX(), listTop - 12, 0xFFFFFFFF);
        super.render(context, mouseX, mouseY, delta);
        if (commands.size() > visibleRowCount()) {
            int barX = scrollbarX();
            int track = listBottom - listTop;
            int thumb = Math.max(12, track * visibleRowCount() / commands.size());
            int maxScroll = commands.size() - visibleRowCount();
            int thumbY = listTop + (track - thumb) * scrollRow / Math.max(1, maxScroll);
            context.fill(barX, listTop, barX + 3, listBottom, 0x55777777);
            context.fill(barX, thumbY, barX + 3, thumbY + thumb, 0xFFFFFFFF);
        }
    }

    private record RowWidgets(int index, Button add, EditBox field, Button expand, Button remove) {}
}
