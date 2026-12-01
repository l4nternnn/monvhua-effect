package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionClient;
import com.kuilunfuzhe.monvhua.features.possession.PossessionPackets;
import com.kuilunfuzhe.monvhua.network.SafeClientNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class PossessionInputRedirectMixin {
    private static boolean monvhua$wasBreaking;

    @Shadow
    private int rightClickDelay;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void monvhua$redirectPossessionAttack(CallbackInfoReturnable<Boolean> cir) {
        if (!PossessionClient.isActive()) {
            return;
        }
        SafeClientNetworking.send(new PossessionPackets.ActionC2S(PossessionPackets.ActionC2S.ATTACK));
        cir.setReturnValue(true);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void monvhua$redirectPossessionBreaking(boolean breaking, CallbackInfo ci) {
        if (!PossessionClient.isActive()) {
            monvhua$wasBreaking = false;
            return;
        }
        if (breaking) {
            SafeClientNetworking.send(new PossessionPackets.ActionC2S(PossessionPackets.ActionC2S.BREAKING));
            Minecraft client = (Minecraft) (Object) this;
            if (client.player != null && !client.player.isUsingItem()) {
                client.player.swing(InteractionHand.MAIN_HAND, true);
            }
        } else if (monvhua$wasBreaking) {
            SafeClientNetworking.send(new PossessionPackets.ActionC2S(PossessionPackets.ActionC2S.BREAK_ABORT));
        }
        monvhua$wasBreaking = breaking;
        ci.cancel();
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void monvhua$redirectPossessionUse(CallbackInfo ci) {
        Minecraft client = (Minecraft) (Object) this;
        if (!PossessionClient.isActive()) {
            return;
        }
        if (client.options.keyUse.isDown() && PossessionClient.beginCancelGesture(client)) {
            ci.cancel();
            return;
        }
        if (rightClickDelay > 0) {
            ci.cancel();
            return;
        }
        rightClickDelay = 4;
        SafeClientNetworking.send(new PossessionPackets.ActionC2S(PossessionPackets.ActionC2S.USE));
        ci.cancel();
    }
}
