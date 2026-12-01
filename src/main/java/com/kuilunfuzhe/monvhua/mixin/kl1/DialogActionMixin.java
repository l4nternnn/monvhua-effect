package com.kuilunfuzhe.monvhua.mixin.kl1;

import com.kuilunfuzhe.monvhua.features.kl1.Kl1Integration;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
abstract class DialogActionMixin {
    @Inject(method = "handleCustomClickAction", at = @At("HEAD"), cancellable = true)
    private void monvhua$dispatch(ServerboundCustomClickActionPacket packet, CallbackInfo ci) {
        if ((Object) this instanceof ServerGamePacketListenerImpl handler && Kl1Integration.handles(packet.id())) {
            var server = handler.getPlayer().getServer();
            int receivedTick = server.getTickCount();
            server.execute(() -> {
                if (handler.isAcceptingMessages()) {
                    Kl1Integration.handle(handler.getPlayer(), packet, receivedTick);
                }
            });
            ci.cancel();
        }
    }
}
