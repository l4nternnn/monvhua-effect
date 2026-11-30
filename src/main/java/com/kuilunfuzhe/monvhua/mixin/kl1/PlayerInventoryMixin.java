package com.kuilunfuzhe.monvhua.mixin.kl1;

import com.kuilunfuzhe.monvhua.features.kl1.Kl1Integration;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

@Mixin(PlayerInventory.class)
abstract class PlayerInventoryMixin {
    @Shadow @Final public PlayerEntity player;

    @Inject(method = {"setStack", "markDirty", "clear", "dropAll", "removeOne"}, at = @At("RETURN"))
    private void monvhua$inventoryChanged(CallbackInfo ci) {
        if (player instanceof ServerPlayerEntity serverPlayer) {
            Kl1Integration.inventoryChanged(serverPlayer);
        }
    }

    @Inject(method = {"removeStack(II)Lnet/minecraft/item/ItemStack;",
            "removeStack(I)Lnet/minecraft/item/ItemStack;", "dropSelectedItem"}, at = @At("RETURN"))
    private void monvhua$stackRemoved(CallbackInfoReturnable<ItemStack> cir) {
        if (!cir.getReturnValue().isEmpty() && player instanceof ServerPlayerEntity serverPlayer) {
            Kl1Integration.inventoryChanged(serverPlayer);
        }
    }

    @Inject(method = "insertStack(ILnet/minecraft/item/ItemStack;)Z", at = @At("RETURN"))
    private void monvhua$stackInserted(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && player instanceof ServerPlayerEntity serverPlayer) {
            Kl1Integration.inventoryChanged(serverPlayer);
        }
    }

    @Inject(method = "remove", at = @At("RETURN"))
    private void monvhua$matchingStacksRemoved(Predicate<ItemStack> filter, int maxCount, Inventory crafting,
                                               CallbackInfoReturnable<Integer> cir) {
        if (maxCount != 0 && cir.getReturnValueI() > 0 && player instanceof ServerPlayerEntity serverPlayer) {
            Kl1Integration.inventoryChanged(serverPlayer);
        }
    }
}
