package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.bodypose.editor.BodyPoseEditorFragment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public abstract class BodyPoseChatHudMixin {
    @Unique
    private boolean monvhua$bodyPoseChatShifted;

    @Inject(method = "render", at = @At("HEAD"))
    private void monvhua$shiftBodyPoseWorldPreviewChat(GuiGraphics context, int tickCounter, int mouseX, int mouseY,
                                                       boolean focused, CallbackInfo ci) {
        monvhua$bodyPoseChatShifted = false;
        int offset = BodyPoseEditorFragment.getWorldPlacementChatOffset();
        if (offset <= 0) {
            return;
        }
        Matrix3x2fStack matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate(offset, 0.0F);
        monvhua$bodyPoseChatShifted = true;
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void monvhua$restoreBodyPoseWorldPreviewChat(GuiGraphics context, int tickCounter, int mouseX, int mouseY,
                                                         boolean focused, CallbackInfo ci) {
        if (monvhua$bodyPoseChatShifted) {
            context.pose().popMatrix();
            monvhua$bodyPoseChatShifted = false;
        }
    }
}
