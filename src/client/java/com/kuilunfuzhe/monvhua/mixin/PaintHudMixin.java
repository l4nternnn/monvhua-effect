package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.paint.PaintOverlayClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Gui.class)
public abstract class PaintHudMixin {
    @Inject(method = "shouldRenderDebugCrosshair", at = @At("HEAD"), cancellable = true)
    private void monvhua$hidePaintEditorCrosshair(CallbackInfoReturnable<Boolean> cir) {
        if (PaintOverlayClient.shouldSuppressVanillaCrosshair(Minecraft.getInstance())) {
            cir.setReturnValue(false);
        }
    }
}
