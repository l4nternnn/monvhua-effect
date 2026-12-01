package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.client.imitate.SilenceClientManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundManager.class)
public class SoundManagerMixin {

    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void onPlay(SoundInstance sound, CallbackInfoReturnable<?> cir) {
        Minecraft client = Minecraft.getInstance();

        if (client == null || client.player == null) {
            return;
        }

        if (SilenceClientManager.isPlayerSilenced(client.player.getUUID())) {
            cir.cancel();
        }
    }
}