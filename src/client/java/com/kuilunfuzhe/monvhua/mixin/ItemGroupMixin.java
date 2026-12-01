package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.item.ModItemGroups;
import com.kuilunfuzhe.monvhua.renderer.Font_Render;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CreativeModeTab.class)
public abstract class ItemGroupMixin {
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void monvhua$rainbowMainItemGroupName(CallbackInfoReturnable<Component> cir) {
        CreativeModeTab group = (CreativeModeTab) (Object) this;
        ResourceLocation id = BuiltInRegistries.CREATIVE_MODE_TAB.getKey(group);
        if (ModItemGroups.MAIN_GROUP_KEY.location().equals(id)) {
            cir.setReturnValue(Font_Render.createMainGroupName());
        }
    }
}
