package com.kuilunfuzhe.monvhua.mixin;

import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class WallEyeChatLinkMixin extends Screen {
    protected WallEyeChatLinkMixin(Component title) {
        super(title);
    }

    @Shadow
    protected abstract Style getComponentStyleAt(double mouseX, double mouseY);

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void monvhua$openWallEyeLink(double mouseX, double mouseY, int button,
                                        CallbackInfoReturnable<Boolean> result) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return;
        Style style = getComponentStyleAt(mouseX, mouseY);
        if (style != null && style.getClickEvent() instanceof ClickEvent.RunCommand click
                && click.command().startsWith("/monvhua-wall-eye-journal ")
                && handleComponentClicked(style)) {
            result.setReturnValue(true);
        }
    }
}
