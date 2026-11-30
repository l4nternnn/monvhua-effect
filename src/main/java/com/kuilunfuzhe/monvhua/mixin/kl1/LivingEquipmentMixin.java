package com.kuilunfuzhe.monvhua.mixin.kl1;

import com.kuilunfuzhe.monvhua.features.kl1.Kl1Integration;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEquipmentMixin {
    @Inject(method = "onEquipStack", at = @At("RETURN"))
    private void monvhua$equipmentChanged(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayerEntity player) {
            Kl1Integration.inventoryChanged(player);
        }
    }
}
