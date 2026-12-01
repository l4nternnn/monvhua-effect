package com.kuilunfuzhe.monvhua.network.hold_hands;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record HoldHandsInteractC2SPacket(int entityId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HoldHandsInteractC2SPacket> ID =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "hold_hands_interact"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HoldHandsInteractC2SPacket> CODEC =
            StreamCodec.composite(ByteBufCodecs.INT, HoldHandsInteractC2SPacket::entityId, HoldHandsInteractC2SPacket::new);

    private static boolean registered;

    public static void register() {
        if (!registered) {
            PayloadTypeRegistry.playC2S().register(ID, CODEC);
            registered = true;
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
