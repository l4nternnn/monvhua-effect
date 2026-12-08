package com.kuilunfuzhe.monvhua.features.forensics.cards;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class ClueExplanationScreen extends ClueFolioScreen {
    private static final String DIRECTORY = "explantion/";
    private static final ResourceLocation DOCUMENT =
        ResourceLocation.fromNamespaceAndPath("monvhua", DIRECTORY + "forensices_explantion.md");
    private static final Pattern IMAGE_LINK = Pattern.compile("!\\[([^]]*)]\\(([^)]+)\\)");
    private static final Pattern SCREENSHOT = Pattern.compile("(?:\\./)?(screenshot/[a-z0-9_./-]+\\.png)");

    private final ClueCardPersonalScreen parent;
    private final List<TextRow> textRows = new ArrayList<>();
    private final List<Picture> pictures = new ArrayList<>();
    private int contentHeight;
    private double scroll;

    private record TextRow(FormattedCharSequence text, int top) {}
    private record Picture(ResourceLocation id, int top, int width, int height, int sourceWidth, int sourceHeight) {}

    ClueExplanationScreen(ClueCardPersonalScreen parent) {
        super("线索说明");
        this.parent = parent;
    }

    @Override
    protected void init() {
        layout(640, 400);
        button("返回卷宗", fx + fw - 82, fy + 6, 70, this::onClose);
        textRows.clear();
        pictures.clear();
        contentHeight = 0;
        var resource = minecraft.getResourceManager().getResource(DOCUMENT);
        if (resource.isEmpty()) {
            addText("未找到线索说明。");
        } else {
            try (var reader = new BufferedReader(new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8))) {
                for (String line; (line = reader.readLine()) != null;) {
                    addLine(line.strip());
                }
            } catch (IOException exception) {
                addText("读取线索说明失败。");
                MonvhuaMod.LOGGER.warn("Unable to read clue explanation {}", DOCUMENT, exception);
            }
        }
        scroll = Math.clamp(scroll, 0, maxScroll());
    }

    private void addLine(String line) {
        var matcher = IMAGE_LINK.matcher(line);
        int start = 0;
        while (matcher.find()) {
            addText(line.substring(start, matcher.start()));
            if (!addPicture(matcher.group(2))) addText("图片不可用（" + matcher.group(1) + "）");
            start = matcher.end();
        }
        addText(line.substring(start));
        contentHeight += 5;
    }

    private void addText(String raw) {
        String text = raw.strip().replaceFirst("^#{1,6}\\s+", "");
        if (text.isEmpty()) return;
        for (var row : font.split(Component.literal(text), textWidth())) {
            textRows.add(new TextRow(row, contentHeight));
            contentHeight += RULE_STEP;
        }
    }

    private boolean addPicture(String reference) {
        var path = SCREENSHOT.matcher(reference.strip());
        if (!path.matches() || path.group(1).contains("..")) return false;
        var id = ResourceLocation.fromNamespaceAndPath("monvhua", DIRECTORY + path.group(1));
        var resource = minecraft.getResourceManager().getResource(id);
        if (resource.isEmpty()) return false;
        try (var input = resource.get().open(); var image = NativeImage.read(input)) {
            int sourceWidth = image.getWidth();
            int sourceHeight = image.getHeight();
            double scale = Math.min(1, Math.min(textWidth() / (double) sourceWidth, 160.0 / sourceHeight));
            int drawWidth = Math.max(1, (int) (sourceWidth * scale));
            int drawHeight = Math.max(1, (int) (sourceHeight * scale));
            contentHeight += 4;
            pictures.add(new Picture(id, contentHeight, drawWidth, drawHeight, sourceWidth, sourceHeight));
            contentHeight += drawHeight + 5;
            return true;
        } catch (IOException | RuntimeException exception) {
            MonvhuaMod.LOGGER.warn("Unable to load clue explanation image {}", id, exception);
            return false;
        }
    }

    private int textWidth() { return Math.max(1, fw - 38); }
    private int top() { return fy + 36; }
    private int bottom() { return fy + fh - 14; }
    private int maxScroll() { return Math.max(0, contentHeight - (bottom() - top())); }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical != 0 && x >= fx && x < fx + fw && y >= top() && y < bottom()) {
            scroll = Math.clamp(scroll - vertical * RULE_STEP * 3, 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        background(graphics, "");
        int x = fx + 16;
        int origin = top() - (int) scroll;
        graphics.enableScissor(x, top(), x + textWidth(), bottom());
        for (var row : textRows) {
            int y = origin + row.top();
            if (y + font.lineHeight > top() && y < bottom()) {
                graphics.drawString(font, row.text(), x, y, INK, false);
            }
        }
        for (var picture : pictures) {
            int y = origin + picture.top();
            if (y + picture.height() > top() && y < bottom()) {
                int imageX = x + (textWidth() - picture.width()) / 2;
                graphics.blit(RenderPipelines.GUI_TEXTURED, picture.id(), imageX, y, 0f, 0f,
                    picture.width(), picture.height(), picture.sourceWidth(), picture.sourceHeight(),
                    picture.sourceWidth(), picture.sourceHeight());
            }
        }
        graphics.disableScissor();
        if (maxScroll() > 0) {
            int track = bottom() - top();
            int handle = Math.min(track, Math.max(10, track * track / contentHeight));
            int y = top() + (int) (scroll / maxScroll() * (track - handle));
            int barX = fx + fw - 14;
            graphics.fill(barX, top(), barX + 2, bottom(), 0x305f4b35);
            graphics.fill(barX, y, barX + 2, y + handle, BRASS);
        }
        super.render(graphics, mouseX, mouseY, delta);
    }

    static final class HelpButton extends Button {
        private static final ResourceLocation ICON =
            ResourceLocation.fromNamespaceAndPath("monvhua", "textures/gui/q_mark.png");

        HelpButton(int x, int y, Runnable action) {
            super(x, y, 18, 18, Component.literal("线索说明"), button -> action.run(), DEFAULT_NARRATION);
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            boolean highlighted = isHoveredOrFocused();
            graphics.fill(getX(), getY(), getX() + 18, getY() + 18, highlighted ? 0xffd2c4a3 : 0xffbaaa86);
            graphics.renderOutline(getX(), getY(), 18, 18, highlighted ? RED : BRASS);
            var client = Minecraft.getInstance();
            if (client.getResourceManager().getResource(ICON).isPresent()) {
                graphics.blit(RenderPipelines.GUI_TEXTURED, ICON, getX() + 1, getY() + 1, 0, 0, 16, 16, 16, 16);
            } else {
                graphics.drawCenteredString(client.font, "?", getX() + 9, getY() + 4, INK);
            }
        }
    }
}
