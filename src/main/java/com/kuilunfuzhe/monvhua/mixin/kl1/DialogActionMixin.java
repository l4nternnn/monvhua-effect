package com.kuilunfuzhe.monvhua.mixin.kl1;

import com.kuilunfuzhe.monvhua.features.kl1.Kl1Integration;
import net.minecraft.network.packet.c2s.common.CustomClickActionC2SPacket;
import net.minecraft.server.network.ServerCommonNetworkHandler;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonNetworkHandler.class)
abstract class DialogActionMixin {
    @Inject(method = "onCustomClickAction", at = @At("HEAD"), cancellable = true)
    private void monvhua$dispatch(CustomClickActionC2SPacket packet, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayNetworkHandler handler && Kl1Integration.handles(packet.id())) {
            var server = handler.getPlayer().getServer();
            int receivedTick = server.getTicks();
            server.execute(() -> {
                if (handler.isConnectionOpen()) {
                    Kl1Integration.handle(handler.getPlayer(), packet, receivedTick);
                }
            });
            ci.cancel();
        }
    }
}
