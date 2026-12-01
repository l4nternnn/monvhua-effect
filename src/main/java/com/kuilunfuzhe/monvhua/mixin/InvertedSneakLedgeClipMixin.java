package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class InvertedSneakLedgeClipMixin {
    @Inject(method = "isStayingOnGroundSurface", at = @At("HEAD"), cancellable = true)
    private void monvhua$disableNormalSneakLedgeClipInInvertedArea(CallbackInfoReturnable<Boolean> cir) {
        Player player = (Player) (Object) this;
        if (GravityMagic.isInInvertedArea(player) || GravityMagic.hasNonNormalSurfaceGravity(player)) {
            cir.setReturnValue(false);
        }
    }
}
