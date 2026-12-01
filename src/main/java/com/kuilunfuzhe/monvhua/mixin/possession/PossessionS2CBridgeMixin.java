package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionManager;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mirrors target-owned mod state to the controller's client. */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class PossessionS2CBridgeMixin {
    private static final ThreadLocal<Boolean> FORWARDING = ThreadLocal.withInitial(() -> false);

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
    private void monvhua$mirrorPossessedTargetPayload(Packet<?> packet, CallbackInfo ci) {
        if (Boolean.TRUE.equals(FORWARDING.get())
                || !isPossessionViewPacket(packet)
                || !((Object) this instanceof ServerGamePacketListenerImpl handler)) {
            return;
        }

        ServerPlayer target = handler.player;
        ServerPlayer controller = PossessionManager.getController(target);
        if (controller == null || controller == target) {
            return;
        }

        FORWARDING.set(true);
        try {
            controller.connection.send(packet);
        } finally {
            FORWARDING.set(false);
        }
    }

    private static boolean isPossessionViewPacket(Packet<?> packet) {
        return packet instanceof ClientboundCustomPayloadPacket
                || packet instanceof ClientboundLevelChunkWithLightPacket
                || packet instanceof ClientboundBlockUpdatePacket
                || packet instanceof ClientboundSectionBlocksUpdatePacket
                || packet instanceof ClientboundBlockEntityDataPacket
                || packet instanceof ClientboundLightUpdatePacket
                || packet instanceof ClientboundAddEntityPacket
                || packet instanceof ClientboundRemoveEntitiesPacket
                || packet instanceof ClientboundTeleportEntityPacket
                || packet instanceof ClientboundEntityPositionSyncPacket
                || packet instanceof ClientboundSetEntityMotionPacket
                || packet instanceof ClientboundSetEntityDataPacket
                || packet instanceof ClientboundAnimatePacket
                || packet instanceof ClientboundDamageEventPacket
                || packet instanceof ClientboundEntityEventPacket
                || packet instanceof ClientboundUpdateMobEffectPacket
                || packet instanceof ClientboundSetEquipmentPacket;
    }
}
