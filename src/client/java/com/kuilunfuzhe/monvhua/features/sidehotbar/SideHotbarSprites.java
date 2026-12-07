package com.kuilunfuzhe.monvhua.features.sidehotbar;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.ResourceLocation;

public final class SideHotbarSprites {
    public static final int WIDTH = 42;
    public static final int HEIGHT = 22;
    public static final int INVENTORY_WIDTH = SideHotbar.MENU_SPACING * SideHotbar.SIZE + 1;
    public static final int INVENTORY_HEIGHT = SideHotbar.MENU_SPACING + 1;
    private static final ResourceLocation INVENTORY_BACKGROUND =
        guiTexture("side_hotbar_inventory");
    private static final ResourceLocation OLD_INVENTORY_BACKGROUND =
        guiTexture("container/side_hotbar_inventoery");
    private static final ResourceLocation HUD_BACKGROUND_TEXTURE = guiTexture("side_hotbar");
    private static final ResourceLocation HUD_SELECTION_TEXTURE = guiTexture("side_hotbar_selection");
    private static final ResourceLocation BACKGROUND = sprite("monvhua", "side_hotbar");
    private static final ResourceLocation LEGACY_BACKGROUND = sprite("minecraft", "side_hotbar");
    private static final ResourceLocation SELECTION = sprite("monvhua", "side_hotbar_selection");
    private static final ResourceLocation LEGACY_SELECTION = sprite("minecraft", "side_hotbar_selection");

    private SideHotbarSprites() {}

    public static void drawInventoryBackground(GuiGraphics graphics, int x, int y) {
        if (drawTexture(graphics, INVENTORY_BACKGROUND, x, y, INVENTORY_WIDTH, INVENTORY_HEIGHT)
            || drawTexture(graphics, OLD_INVENTORY_BACKGROUND, x, y, INVENTORY_WIDTH, INVENTORY_HEIGHT)) return;
        graphics.fill(x, y, x + INVENTORY_WIDTH, y + INVENTORY_HEIGHT, 0xFF353535);
        for (int i = 0; i < SideHotbar.SIZE; i++) {
            int left = x + 1 + i * SideHotbar.MENU_SPACING;
            graphics.fill(left, y + 1, left + 17, y + 18, 0xFF777777);
            graphics.fill(left, y + 1, left + 16, y + 17, 0xFF555555);
        }
    }

    public static void drawBackground(GuiGraphics graphics, int x, int y) {
        if (drawTexture(graphics, HUD_BACKGROUND_TEXTURE, x, y, WIDTH, HEIGHT)) return;
        var id = find(BACKGROUND, LEGACY_BACKGROUND);
        if (id != null) {
            var contents = Minecraft.getInstance().getGuiSprites().getSprite(id).contents();
            if (contents.width() == 182 && contents.height() == HEIGHT) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, id, 182, HEIGHT, 0, 0, x, y, WIDTH - 1, HEIGHT);
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, id, 182, HEIGHT, 181, 0, x + WIDTH - 1, y, 1, HEIGHT);
                return;
            }
            if ((long) contents.width() * HEIGHT == (long) contents.height() * WIDTH) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, id, x, y, WIDTH, HEIGHT);
                return;
            }
        }
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, 0xFF353535);
        for (int i = 0; i < SideHotbar.SIZE; i++) {
            int left = x + 1 + i * SideHotbar.SPACING;
            graphics.fill(left, y + 1, left + 20, y + 21, 0xFF777777);
            graphics.fill(left + 1, y + 2, left + 19, y + 20, 0xFF262626);
        }
    }

    public static void drawSelection(GuiGraphics graphics, int x, int y) {
        if (drawTexture(graphics, HUD_SELECTION_TEXTURE, x - 1, y - 1, 24, 23)) return;
        var id = find(SELECTION, LEGACY_SELECTION);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
            id == null ? sprite("minecraft", "hotbar_selection") : id, x - 1, y - 1, 24, 23);
    }

    private static ResourceLocation find(ResourceLocation preferred, ResourceLocation legacy) {
        if (hasSprite(preferred)) return preferred;
        return hasSprite(legacy) ? legacy : null;
    }

    private static boolean hasSprite(ResourceLocation sprite) {
        var minecraft = Minecraft.getInstance();
        return minecraft.getResourceManager().getResource(
            sprite.withPath("textures/gui/sprites/" + sprite.getPath() + ".png")).isPresent()
            && minecraft.getGuiSprites().getSprite(sprite).contents().name().equals(sprite);
    }

    private static boolean drawTexture(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                                       int width, int height) {
        if (Minecraft.getInstance().getResourceManager().getResource(texture).isEmpty()) return false;
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, width, height, width, height);
        return true;
    }

    private static ResourceLocation guiTexture(String name) {
        return ResourceLocation.withDefaultNamespace("textures/gui/" + name + ".png");
    }

    private static ResourceLocation sprite(String namespace, String name) {
        return ResourceLocation.fromNamespaceAndPath(namespace, "hud/" + name);
    }
}
