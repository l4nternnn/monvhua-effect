package com.kuilunfuzhe.monvhua.mixin.sidehotbar;

import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbar;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
abstract class SideHotbarInventoryMixin {
    @Shadow @Final public Player player;

    @Inject(method = "setSelectedSlot", at = @At("TAIL"))
    private void monvhua$clearSideSelection(int slot, CallbackInfo ci) {
        SideHotbar.select(player, -1);
    }

    @Inject(method = "getSelectedItem", at = @At("HEAD"), cancellable = true)
    private void monvhua$readSelectedItem(CallbackInfoReturnable<ItemStack> cir) {
        int slot = SideHotbar.selected(player);
        if (slot >= 0) cir.setReturnValue(SideHotbar.of(player).getItem(slot));
    }

    @Inject(method = "setSelectedItem", at = @At("HEAD"), cancellable = true)
    private void monvhua$replaceSelectedItem(ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
        int slot = SideHotbar.selected(player);
        if (slot < 0) return;
        var container = SideHotbar.of(player);
        ItemStack previous = container.getItem(slot);
        container.setItem(slot, stack);
        cir.setReturnValue(previous);
    }

    @Inject(method = "removeFromSelected", at = @At("HEAD"), cancellable = true)
    private void monvhua$dropSelectedItem(boolean wholeStack, CallbackInfoReturnable<ItemStack> cir) {
        int slot = SideHotbar.selected(player);
        if (slot < 0) return;
        var container = SideHotbar.of(player);
        cir.setReturnValue(container.removeItem(slot, wholeStack ? container.getItem(slot).getCount() : 1));
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;inventoryTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private void monvhua$tickVanillaStack(ItemStack stack, Level level, Entity owner, EquipmentSlot slot,
                                          Operation<Void> original) {
        original.call(stack, level, owner,
            slot == EquipmentSlot.MAINHAND && SideHotbar.selected(player) >= 0 ? null : slot);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void monvhua$tickSideSlots(CallbackInfo ci) {
        int selected = SideHotbar.selected(player);
        for (int i = 0; i < SideHotbar.SIZE; i++) {
            ItemStack stack = SideHotbar.of(player).getItem(i);
            if (!stack.isEmpty()) {
                stack.inventoryTick(player.level(), player, i == selected ? EquipmentSlot.MAINHAND : null);
            }
        }
    }
}
