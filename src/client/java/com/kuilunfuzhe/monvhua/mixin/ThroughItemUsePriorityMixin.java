package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.item.through.ThroughItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class ThroughItemUsePriorityMixin {
    @Shadow
    private int rightClickDelay;

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void monvhua$prioritizeThroughItemUse(CallbackInfo ci) {
        Minecraft client = (Minecraft) (Object) this;
        if (client.player == null || client.gameMode == null) {
            return;
        }
        if (!ThroughItem.isHoldingSecrecy(client.player.getMainHandItem())) {
            return;
        }

        InteractionResult result = client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
        if (!result.consumesAction()) {
            return;
        }
        rightClickDelay = 4;
        ci.cancel();
    }
}
