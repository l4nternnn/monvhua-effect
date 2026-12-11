package com.kuilunfuzhe.monvhua.mixin.magicrefill;

import com.kuilunfuzhe.monvhua.features.magicrefill.MagicRefill;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
abstract class PhoneActionMixin {
    @Inject(method = "handleCustomClickAction", at = @At("HEAD"), cancellable = true)
    private void monvhua$dispatch(ServerboundCustomClickActionPacket packet, CallbackInfo ci) {
        if ((Object) this instanceof ServerGamePacketListenerImpl handler && MagicRefill.handles(packet.id())) {
            var server = handler.getPlayer().getServer();
            int receivedTick = server.getTickCount();
            server.execute(() -> {
                if (handler.isAcceptingMessages()) {
                    MagicRefill.handle(handler.getPlayer(), packet, receivedTick);
                }
            });
            ci.cancel();
        }
    }
}
