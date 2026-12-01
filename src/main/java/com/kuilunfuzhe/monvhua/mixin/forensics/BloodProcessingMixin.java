package com.kuilunfuzhe.monvhua.mixin.forensics;

import com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTransferService;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block unsupported transformations at their result, while allowing inputs to be recovered. */
@Mixin(AbstractContainerMenu.class)
public abstract class BloodProcessingMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void monvhua$protectEvidence(int slot, int button, ClickType action, Player player, CallbackInfo ci) {
        if (player.level().isClientSide) return;
        AbstractContainerMenu handler = (AbstractContainerMenu)(Object)this;
        int result = -1, start = 0, end = 0;
        if (handler instanceof AnvilMenu || handler instanceof GrindstoneMenu) { result = 2; end = 2; }
        else if (handler instanceof SmithingMenu) { result = 3; end = 3; }
        else if (handler instanceof CraftingMenu) { result = 0; start = 1; end = 10; }
        else if (handler instanceof InventoryMenu) { result = 0; start = 1; end = 5; }
        if (result < 0 || (slot != result && action != ClickType.PICKUP_ALL)) return;
        boolean stained = false;
        for (int i = start; i < end; i++) stained |= BloodTransferService.stained(handler.getSlot(i).getItem());
        if (!stained) return;
        if (handler instanceof AnvilMenu && handler.getSlot(1).getItem().isEmpty()) {
            var original = handler.getSlot(0).getItem(); var output = handler.getSlot(2).getItem();
            if (!output.isEmpty()) {
                var data = output.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
                data.putString(BloodTransferService.ITEM_REF, BloodTransferService.itemRef(original));
                output.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
            }
            return;
        }
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("带血物品暂不支持此加工，请取回原物品；单件改名可以保留残留"), true);
        ci.cancel();
    }
}
