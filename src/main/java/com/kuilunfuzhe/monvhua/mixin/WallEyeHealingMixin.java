package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.evil_eyes.server.WallEyeParasites;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public abstract class WallEyeHealingMixin {
    @ModifyVariable(method = "heal(F)V", at = @At("HEAD"), argsOnly = true)
    private float monvhua$scaleHealing(float amount) {
        if (amount > 0 && (Object) this instanceof ServerPlayer player) {
            return amount * WallEyeParasites.healingMultiplier(player);
        }
        return amount;
    }
}
