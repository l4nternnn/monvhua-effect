package com.kuilunfuzhe.monvhua.mixin.forensics;
import com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTransferService;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class BloodFurnaceMixin {
    @Inject(method = "canBurn", at = @At("HEAD"), cancellable = true)
    private static void monvhua$preserveResidue(RegistryAccess registries, RecipeHolder<? extends AbstractCookingRecipe> recipe,
            SingleRecipeInput input, NonNullList<ItemStack> inventory, int max, CallbackInfoReturnable<Boolean> cir) {
        if (!inventory.isEmpty() && BloodTransferService.stained(inventory.getFirst())) cir.setReturnValue(false);
    }
}
