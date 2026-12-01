package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class PossessionInventoryScreenMixin {
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected AbstractContainerMenu menu;

    @Inject(method = "render", at = @At("TAIL"))
    private void monvhua$renderTargetInventory(GuiGraphics context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (!PossessionClient.isActive() || client.player == null || !((Object) this instanceof InventoryScreen)) {
            return;
        }

        ItemStack hovered = ItemStack.EMPTY;
        for (Slot slot : menu.slots) {
            if (slot.container != client.player.getInventory() || slot.getContainerSlot() < 0) {
                continue;
            }
            int slotX = leftPos + slot.x;
            int slotY = topPos + slot.y;
            ItemStack stack = PossessionClient.getTargetInventoryStack(slot.getContainerSlot());
            context.fill(slotX - 1, slotY - 1, slotX + 17, slotY + 17, 0xFF1F1F25);
            if (!stack.isEmpty()) {
                context.renderItem(stack, slotX, slotY);
                context.renderItemDecorations(client.font, stack, slotX, slotY);
            }
            if (mouseX >= slotX && mouseX < slotX + 16 && mouseY >= slotY && mouseY < slotY + 16) {
                hovered = stack;
            }
        }
        if (!hovered.isEmpty()) {
            context.setTooltipForNextFrame(client.font, hovered, mouseX, mouseY);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void monvhua$protectControllerInventory(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        Minecraft client = Minecraft.getInstance();
        if (!PossessionClient.isActive() || client.player == null || !((Object) this instanceof InventoryScreen)) {
            return;
        }
        for (Slot slot : menu.slots) {
            if (slot.container != client.player.getInventory()
                    || mouseX < leftPos + slot.x || mouseX >= leftPos + slot.x + 16
                    || mouseY < topPos + slot.y || mouseY >= topPos + slot.y + 16) {
                continue;
            }
            if (slot.getContainerSlot() >= 0 && slot.getContainerSlot() < 9) {
                PossessionClient.requestTargetSlot(slot.getContainerSlot());
            }
            cir.setReturnValue(true);
            return;
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void monvhua$redirectPossessionHotbarKeys(int keyCode, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        Minecraft client = Minecraft.getInstance();
        if (!PossessionClient.isActive() || !((Object) this instanceof InventoryScreen)) {
            return;
        }
        for (int slot = 0; slot < client.options.keyHotbarSlots.length; slot++) {
            if (client.options.keyHotbarSlots[slot].matches(keyCode, scanCode)) {
                PossessionClient.requestTargetSlot(slot);
                cir.setReturnValue(true);
                return;
            }
        }
    }
}
