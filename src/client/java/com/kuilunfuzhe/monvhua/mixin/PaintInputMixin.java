package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.paint.PaintOverlayClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class PaintInputMixin {
    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void monvhua$consumePaintBrushColorSlots(CallbackInfo ci) {
        PaintOverlayClient.consumeBrushColorSlotKeys((Minecraft) (Object) this);
    }

    @Inject(method = "pickBlock", at = @At("HEAD"), cancellable = true)
    private void monvhua$replacePaintBrushPickBlock(CallbackInfo ci) {
        Minecraft client = (Minecraft) (Object) this;
        if (!PaintOverlayClient.isBrushInputActive(client)) {
            return;
        }
        PaintOverlayClient.handleBrushPickInput(client);
        ci.cancel();
    }
}
