package com.kuilunfuzhe.monvhua.mixin.sidehotbar;

import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbar;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class SideHotbarPlayerMixin implements SideHotbar.Holder {
    @Unique
    private SimpleContainer monvhua$slots;
    @Unique
    private int monvhua$selection = -1;

    @Override
    public int monvhua$sideSelection() {
        return monvhua$selection;
    }

    @Override
    public void monvhua$sideSelection(int slot) {
        monvhua$selection = slot;
    }

    @Override
    public SimpleContainer monvhua$sideHotbar() {
        // InventoryMenu is constructed during the Player constructor.
        if (monvhua$slots == null) monvhua$slots = new SimpleContainer(SideHotbar.SIZE);
        return monvhua$slots;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void monvhua$saveSideHotbar(ValueOutput output, CallbackInfo ci) {
        for (int i = 0; i < SideHotbar.SIZE; i++) {
            ItemStack stack = monvhua$sideHotbar().getItem(i);
            if (!stack.isEmpty()) output.store("monvhua:side_hotbar_" + i, ItemStack.CODEC, stack);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void monvhua$loadSideHotbar(ValueInput input, CallbackInfo ci) {
        for (int i = 0; i < SideHotbar.SIZE; i++) {
            monvhua$sideHotbar().setItem(i, input.read("monvhua:side_hotbar_" + i, ItemStack.CODEC)
                .orElse(ItemStack.EMPTY));
        }
    }

    @Inject(method = "dropEquipment", at = @At("TAIL"))
    private void monvhua$dropSideHotbar(ServerLevel level, CallbackInfo ci) {
        if (level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        Player player = (Player) (Object) this;
        for (int i = 0; i < SideHotbar.SIZE; i++) {
            ItemStack stack = monvhua$sideHotbar().removeItemNoUpdate(i);
            if (!stack.isEmpty() && !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                player.drop(stack, true, false);
            }
        }
    }
}
