package com.kuilunfuzhe.monvhua.mixin.magicrefill;

import com.kuilunfuzhe.monvhua.features.magicrefill.MagicRefill;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

@Mixin(Inventory.class)
abstract class PlayerInventoryMixin {
    @Shadow @Final public Player player;

    @Inject(method = {"setItem", "setChanged", "clearContent", "dropAll", "removeItem(Lnet/minecraft/world/item/ItemStack;)V"}, at = @At("RETURN"))
    private void monvhua$inventoryChanged(CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer) {
            MagicRefill.inventoryChanged(serverPlayer);
        }
    }

    @Inject(method = {"removeItem(II)Lnet/minecraft/world/item/ItemStack;",
            "removeItemNoUpdate(I)Lnet/minecraft/world/item/ItemStack;", "removeFromSelected"}, at = @At("RETURN"))
    private void monvhua$stackRemoved(CallbackInfoReturnable<ItemStack> cir) {
        if (!cir.getReturnValue().isEmpty() && player instanceof ServerPlayer serverPlayer) {
            MagicRefill.inventoryChanged(serverPlayer);
        }
    }

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"))
    private void monvhua$stackInserted(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && player instanceof ServerPlayer serverPlayer) {
            MagicRefill.inventoryChanged(serverPlayer);
        }
    }

    @Inject(method = "clearOrCountMatchingItems", at = @At("RETURN"))
    private void monvhua$matchingStacksRemoved(Predicate<ItemStack> filter, int maxCount, Container crafting,
                                               CallbackInfoReturnable<Integer> cir) {
        if (maxCount != 0 && cir.getReturnValueI() > 0 && player instanceof ServerPlayer serverPlayer) {
            MagicRefill.inventoryChanged(serverPlayer);
        }
    }
}
