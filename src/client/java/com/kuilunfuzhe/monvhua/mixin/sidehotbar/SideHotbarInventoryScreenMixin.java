package com.kuilunfuzhe.monvhua.mixin.sidehotbar;

import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbar;
import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbarSprites;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
abstract class SideHotbarInventoryScreenMixin extends AbstractRecipeBookScreen<InventoryMenu> {
    private SideHotbarInventoryScreenMixin(InventoryMenu menu, RecipeBookComponent<?> recipes, Inventory inventory, Component title) {
        super(menu, recipes, inventory, title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void monvhua$initializeSlots(CallbackInfo ci) {
        monvhua$positionSlots();
    }

    @Inject(method = "onRecipeBookButtonClick", at = @At("TAIL"))
    private void monvhua$repositionSlots(CallbackInfo ci) {
        monvhua$positionSlots();
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void monvhua$renderSideHotbarBackground(GuiGraphics graphics, float delta, int mouseX, int mouseY,
                                                  CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null && SideHotbar.isAvailable(player)) {
            monvhua$positionSlots();
            SideHotbarSprites.drawInventoryBackground(graphics, leftPos + monvhua$sideX() - 1, topPos + monvhua$sideY() - 1);
        }
    }

    @Unique
    private void monvhua$positionSlots() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        int x = monvhua$sideX();
        int y = monvhua$sideY();
        var container = SideHotbar.of(player);
        for (var slot : menu.slots) {
            if (slot.container == container) {
                var movable = (SideHotbarSlotAccessor) slot;
                movable.monvhua$setX(x + slot.getContainerSlot() * SideHotbar.MENU_SPACING);
                movable.monvhua$setY(y);
            }
        }
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        var player = Minecraft.getInstance().player;
        if (player != null && SideHotbar.isAvailable(player)) {
            int x = left + monvhua$sideX() - 1;
            int y = top + monvhua$sideY() - 1;
            if (mouseX >= x && mouseX < x + SideHotbarSprites.INVENTORY_WIDTH
                && mouseY >= y && mouseY < y + SideHotbarSprites.INVENTORY_HEIGHT) return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }

    @Unique
    private boolean monvhua$canPlaceLeft() {
        // The open recipe book shifts the inventory to the right and occupies its left side.
        return leftPos <= (width - imageWidth) / 2 + 10 && leftPos >= 1 - SideHotbar.MENU_X;
    }

    @Unique
    private int monvhua$sideX() {
        if (monvhua$canPlaceLeft()) return SideHotbar.MENU_X;
        return monvhua$sideY() == 62 ? 119 : 8;
    }

    @Unique
    private int monvhua$sideY() {
        if (monvhua$canPlaceLeft()) return SideHotbar.MENU_Y;
        if (height - topPos - imageHeight >= SideHotbarSprites.INVENTORY_HEIGHT + 2) return imageHeight + 3;
        // Compact screen: fit to the right of the offhand slot inside the inventory window.
        return 62;
    }
}
