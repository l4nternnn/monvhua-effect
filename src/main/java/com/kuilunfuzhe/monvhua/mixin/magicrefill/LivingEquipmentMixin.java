package com.kuilunfuzhe.monvhua.mixin.magicrefill;

import com.kuilunfuzhe.monvhua.features.magicrefill.MagicRefill;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEquipmentMixin {
    @Inject(method = "onEquipItem", at = @At("RETURN"))
    private void monvhua$equipmentChanged(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            MagicRefill.inventoryChanged(player);
        }
    }
}
