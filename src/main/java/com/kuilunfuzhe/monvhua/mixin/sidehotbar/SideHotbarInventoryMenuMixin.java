package com.kuilunfuzhe.monvhua.mixin.sidehotbar;

import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbar;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InventoryMenu.class)
abstract class SideHotbarInventoryMenuMixin extends AbstractCraftingMenu {
    private SideHotbarInventoryMenuMixin() {
        super(null, 0, 2, 2);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void monvhua$appendSlots(Inventory inventory, boolean active, Player owner, CallbackInfo ci) {
        for (int i = 0; i < SideHotbar.SIZE; i++) {
            addSlot(SideHotbar.menuSlot(owner, i));
        }
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void monvhua$quickMoveOut(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        Slot slot = slots.get(index);
        if (slot.container != SideHotbar.of(player)) return;

        ItemStack stack = slot.getItem();
        if (!slot.mayPickup(player) || stack.isEmpty()) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        ItemStack original = stack.copy();
        if (!moveItemStackTo(stack, InventoryMenu.INV_SLOT_START, InventoryMenu.USE_ROW_SLOT_END, false)) {
            cir.setReturnValue(ItemStack.EMPTY);
            return;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        cir.setReturnValue(original);
    }
}
