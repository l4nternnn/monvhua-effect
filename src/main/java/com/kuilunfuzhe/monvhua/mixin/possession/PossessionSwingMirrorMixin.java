package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionManager;
import com.kuilunfuzhe.monvhua.features.possession.PossessionPackets;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class PossessionSwingMirrorMixin {
    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At("TAIL"))
    private void monvhua$mirrorPossessedSwing(InteractionHand hand, boolean fromServerPlayer, CallbackInfo ci) {
        if (!((Object) this instanceof ServerPlayer target)) {
            return;
        }
        ServerPlayer controller = PossessionManager.getController(target);
        if (controller != null) {
            ServerPlayNetworking.send(controller, new PossessionPackets.SwingS2C(hand));
        }
    }
}
