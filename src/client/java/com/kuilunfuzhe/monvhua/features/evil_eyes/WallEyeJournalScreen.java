package com.kuilunfuzhe.monvhua.features.evil_eyes;

import com.kuilunfuzhe.monvhua.network.evil_eyes.WallEyeJournalPackets.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

public final class WallEyeJournalScreen extends Screen {
    private static final ResourceLocation PAGE = ResourceLocation.fromNamespaceAndPath(
            "monvhua", "textures/wall_eye_journal.png");
    private List<Row> rows;
    private UUID selected;
    private int left, top, bookWidth, bookHeight, split, page;
    private Button action;
    private Button track;
    private Button mapToggle;

    private WallEyeJournalScreen(View view) {
        super(Component.translatable("journal.monvhua.title"));
        rows = view.rows();
        selected = view.selected();
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(View.ID, (packet, context) -> {
            ClairvoyanceHologram.updateTracking(packet.rows());
            if (packet.open()) {
                var screen = new WallEyeJournalScreen(packet);
                Row alert = screen.selection();
                if (alert != null && alert.trackable()) ClairvoyanceHologram.startTracking(alert);
                context.client().setScreen(screen);
            }
            else if (context.client().screen instanceof WallEyeJournalScreen screen) screen.update(packet);
        });
    }

    @Override protected void init() {
        bookWidth = Math.min(384, width - 12);
        bookHeight = Math.min(216, height - 12);
        left = (width - bookWidth) / 2;
        top = (height - bookHeight) / 2;
        split = left + bookWidth * 54 / 100;
        mapToggle = addRenderableWidget(Button.builder(Component.empty(), b -> ClairvoyanceHologram.toggle())
                .tooltip(Tooltip.create(Component.translatable("journal.monvhua.map")))
                .bounds(left + bookWidth - 31, top + 8, 20, 18).build());
        track = addRenderableWidget(Button.builder(Component.literal("➜"), b -> {
            Row row = selection();
            if (row != null && row.trackable()) {
                ClairvoyanceHologram.toggleTracking(row);
            }
        }).tooltip(Tooltip.create(Component.translatable("journal.monvhua.track")))
                .bounds(split + 50, top + bookHeight - 27, 18, 18).build());
        addRenderableWidget(Button.builder(Component.literal("<"), b -> page = Math.max(0, page - 1))
                .bounds(split + 9, top + bookHeight - 27, 18, 18).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> page = Math.min(lastPage(), page + 1))
                .bounds(split + 29, top + bookHeight - 27, 18, 18).build());
        action = addRenderableWidget(Button.builder(Component.empty(), b -> {
            Row row = selection();
            if (row != null) send(row.kind() == 3 ? Operation.WATCH : Operation.DELETE, row.eye());
        }).bounds(split + 70, top + bookHeight - 27, Math.max(20, left + bookWidth - split - 80), 18).build());
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).eye().equals(selected)) page = i / capacity();
    }

    private int capacity() { return Math.max(1, (bookHeight - 64) / 23); }
    private int lastPage() { return Math.max(0, (rows.size() - 1) / capacity()); }
    private Row selection() {
        return rows.stream().filter(row -> row.eye().equals(selected)).findFirst().orElse(null);
    }
    private void update(View packet) {
        rows = packet.rows();
        page = Math.min(page, lastPage());
        if (selection() == null) selected = null;
    }
    private void send(Operation operation, UUID eye) {
        if (ClientPlayNetworking.canSend(Action.ID)) ClientPlayNetworking.send(new Action(operation, eye));
    }
    @Override public void tick() {
        if (!WallEyeClient.inMode() || minecraft.player == null || !minecraft.player.isAlive()
                || com.kuilunfuzhe.monvhua.features.evil_eyes.watch.CameraWatchClientHandler.isActive()
                || !ClairvoyanceGazeAlertClient.hasClairvoyanceInInventory(minecraft.player)) onClose();
    }
    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        mapToggle.setMessage(Component.literal(ClairvoyanceHologram.isEnabled() ? "◈" : "◇"));
        g.fill(0, 0, width, height, 0x99080910);
        g.blit(RenderPipelines.GUI_TEXTURED, PAGE, left, top, 0, 0,
                bookWidth, bookHeight, 384, 216, 384, 216);
        int mapX = left + 11, mapY = top + 32, mapW = split - mapX - 10, mapH = bookHeight - 64;
        g.drawString(font, title, mapX, top + 14, 0xFF352728, false);
        g.fill(mapX, mapY, mapX + mapW, mapY + mapH, 0xFF081B23);
        Row row = selection();
        var marker = row == null ? null : row.discovery() != null ? row.discovery() : row.position();
        if (ClairvoyanceHologram.isEnabled() && mapW > 0 && mapH > 0)
            ClairvoyanceHologram.renderMap(g, partialTick, mapX, mapY, mapW, mapH, marker);
        if (marker != null && minecraft.player != null) {
            Vec3 offset = Vec3.atCenterOf(marker).subtract(minecraft.player.position());
            String detail = "%d, %d, %d · %dm".formatted(marker.getX(), marker.getY(), marker.getZ(), Math.round(offset.length()));
            g.drawString(font, font.plainSubstrByWidth(detail, mapW), mapX, top + bookHeight - 26, 0xFF392C2C, false);
        }
        int x = split + 9, right = left + bookWidth - 9;
        g.drawString(font, Component.translatable("journal.monvhua.eyes"), x, top + 14, 0xFF352728, false);
        if (rows.isEmpty()) g.drawString(font, Component.translatable("journal.monvhua.empty"),
                x, mapY + 5, 0xFF65504A, false);
        for (int i = 0; i < capacity() && page * capacity() + i < rows.size(); i++) {
            Row entry = rows.get(page * capacity() + i);
            int y = mapY + i * 23;
            int background = entry.alert() != 0 ? 0xFFA36562 : 0xFFD7B8A5;
            g.fill(x, y, right, y + 21, background);
            if (entry.eye().equals(selected)) g.renderOutline(x, y, right - x, 21, 0xFF673A41);
            String details = entry.alert() == 0 ? "%ds".formatted(entry.seconds())
                    : Component.translatable("journal.monvhua.anomaly").getString();
            if (minecraft.player != null) {
                BlockPos distanceTarget = entry.trackable() ? entry.destination() : entry.position();
                long distance = Math.round(Vec3.atCenterOf(distanceTarget).distanceTo(minecraft.player.position()));
                details += " · " + distance + "m";
            }
            if (entry.kind() == 3 || ClairvoyanceHologram.isTracking(entry))
                g.renderOutline(x + 2, y + 2, 20, 17, 0xFFEBBE57);
            g.blit(RenderPipelines.GUI_TEXTURED, WallEyeClient.TEXTURE, x + 4, y + 5, 0, 0,
                    16, 11, 24, 16, 192, 16);
            g.drawString(font, font.plainSubstrByWidth(details, Math.max(0, right - x - 28)), x + 25, y + 7, 0xFF241919, false);
        }
        track.active = row != null && row.trackable();
        Row destination = ClairvoyanceHologram.trackedRow();
        if (destination != null && minecraft.player != null) {
            Component label = Component.translatable("journal.monvhua.target",
                    Math.round(Vec3.atCenterOf(destination.destination()).distanceTo(minecraft.player.position())));
            g.drawString(font, font.plainSubstrByWidth(label.getString(), Math.max(0, mapW)),
                    mapX, top + bookHeight - 14, 0xFF78511A, false);
        }
        action.active = row != null;
        action.setMessage(Component.translatable(row != null && row.kind() == 3
                ? "journal.monvhua.watch" : "journal.monvhua.delete"));
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && x >= split + 9 && x < left + bookWidth - 9 && y >= top + 32) {
            int slot = (int) (y - top - 32) / 23;
            int index = page * capacity() + slot;
            if (slot < capacity() && index < rows.size()) {
                selected = rows.get(index).eye();
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }
}
