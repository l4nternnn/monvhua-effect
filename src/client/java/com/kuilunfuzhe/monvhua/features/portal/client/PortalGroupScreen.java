package com.kuilunfuzhe.monvhua.features.portal.client;

import com.kuilunfuzhe.monvhua.features.portal.network.PortalPackets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public class PortalGroupScreen extends Screen {
    private final BlockPos pos;
    private final String selectedGroup;
    private final String[] groups;
    private final int[] endpointCounts;
    private EditBox groupField;

    public PortalGroupScreen(BlockPos pos, String selectedGroup, String[] groups, int[] endpointCounts) {
        super(Component.literal("Light Portal Groups"));
        this.pos = pos.immutable();
        this.selectedGroup = selectedGroup == null ? "" : selectedGroup;
        this.groups = groups == null ? new String[0] : groups;
        this.endpointCounts = endpointCounts == null ? new int[0] : endpointCounts;
    }

    @Override
    protected void init() {
        int panelWidth = 260;
        int x = (width - panelWidth) / 2;
        int y = Math.max(28, height / 2 - 95);
        groupField = addRenderableWidget(new EditBox(font, x + 10, y + 38, panelWidth - 20, 18, Component.literal("Group")));
        groupField.setMaxLength(32);
        groupField.setValue(selectedGroup);
        addRenderableWidget(Button.builder(Component.literal("Create / Bind"), button -> bind(groupField.getValue()))
                .bounds(x + 10, y + 62, 118, 20)
                .build());
        addRenderableWidget(Button.builder(Component.literal("Delete Group"), button -> {
                    ClientPlayNetworking.send(new PortalPackets.DeleteGroupC2S(groupField.getValue()));
                    onClose();
                })
                .bounds(x + 132, y + 62, 118, 20)
                .build());
        int rowY = y + 92;
        for (int i = 0; i < Math.min(groups.length, 5); i++) {
            String group = groups[i];
            int count = i < endpointCounts.length ? endpointCounts[i] : 0;
            int buttonY = rowY + i * 22;
            String label = (isSelectedGroup(group) ? "> " : "") + group + " (" + count + "/2)";
            addRenderableWidget(Button.builder(Component.literal(label), button -> bind(group))
                    .bounds(x + 10, buttonY, panelWidth - 20, 20)
                    .build());
        }
        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(x + 70, y + 210, 120, 20)
                .build());
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        int panelWidth = 260;
        int panelHeight = 240;
        int x = (width - panelWidth) / 2;
        int y = Math.max(28, height / 2 - 95);
        context.fill(x, y, x + panelWidth, y + panelHeight, 0xE0101015);
        context.drawString(font, title, x + 10, y + 10, 0xFFFFFFFF, false);
        context.drawString(font, Component.literal("Group name"), x + 10, y + 27, 0xFFB8DDE8, false);
        context.drawString(font, Component.literal("Existing groups"), x + 10, y + 84, 0xFFB8DDE8, false);
        super.render(context, mouseX, mouseY, delta);
        drawSelectedGroupOutline(context, x, y, panelWidth);
    }

    private void bind(String group) {
        if (group != null && !group.trim().isEmpty()) {
            PortalFramebufferRenderer.requestPreviewCapture(pos);
            ClientPlayNetworking.send(new PortalPackets.BindGroupC2S(pos, group));
            onClose();
        }
    }

    private boolean isSelectedGroup(String group) {
        return group != null && group.equals(selectedGroup);
    }

    private void drawSelectedGroupOutline(GuiGraphics context, int x, int y, int panelWidth) {
        int rowY = y + 92;
        for (int i = 0; i < Math.min(groups.length, 5); i++) {
            if (!isSelectedGroup(groups[i])) {
                continue;
            }
            int buttonY = rowY + i * 22;
            int left = x + 9;
            int right = x + panelWidth - 9;
            int top = buttonY - 1;
            int bottom = buttonY + 21;
            context.fill(left, top, right, top + 1, 0xFF66D9EF);
            context.fill(left, bottom - 1, right, bottom, 0xFF66D9EF);
            context.fill(left, top, left + 1, bottom, 0xFF66D9EF);
            context.fill(right - 1, top, right, bottom, 0xFF66D9EF);
            return;
        }
    }
}
