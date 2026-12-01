package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.item.commandpanel.CommandPanelItems;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps command-panel right-click callbacks while skipping vanilla hand swing transforms. */
@Mixin(Minecraft.class)
public abstract class CommandPanelUseMixin {
    @Shadow private int rightClickDelay;

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void monvhua$useCommandPanelWithoutSwing(CallbackInfo callbackInfo) {
        Minecraft client = (Minecraft) (Object) this;
        if (client.player == null || client.gameMode == null
                || !client.player.getMainHandItem().is(CommandPanelItems.COMMAND_PANEL)) {
            return;
        }

        InteractionResult result = client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
        if (result.consumesAction()) {
            rightClickDelay = 4;
            callbackInfo.cancel();
        }
    }
}
