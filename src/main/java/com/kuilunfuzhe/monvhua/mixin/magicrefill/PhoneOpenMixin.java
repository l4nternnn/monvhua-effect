package com.kuilunfuzhe.monvhua.mixin.magicrefill;

import com.kuilunfuzhe.monvhua.features.magicrefill.MagicRefill;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.mcreator.manosaba.procedures.DakaishiliaoProcedure", remap = false)
abstract class PhoneOpenMixin {
    @Inject(method = "execute", at = @At("HEAD"), cancellable = true, remap = false)
    private static void monvhua$openPhone(Entity entity, CallbackInfo ci) {
        if (entity instanceof ServerPlayer player && MagicRefill.openPhone(player)) {
            ci.cancel();
        }
    }
}
