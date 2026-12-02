package com.kuilunfuzhe.monvhua.mixin.forensics;

import com.kuilunfuzhe.monvhua.features.binding.PlayerBindingFeature;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LeashFenceKnotEntity.class)
abstract class LeashKnotBindingMixin {
    @Inject(method = "notifyLeasheeRemoved", at = @At("HEAD"), cancellable = true)
    private void monvhua$keepKnotWithCustomBindings(Leashable leash, CallbackInfo ci) {
        var knot = (LeashFenceKnotEntity)(Object)this;
        if (!knot.level().isClientSide && PlayerBindingFeature.usesKnot(knot)) ci.cancel();
    }
}
