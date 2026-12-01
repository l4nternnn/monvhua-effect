package com.kuilunfuzhe.monvhua.network.imitate;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RequestSilenceTargetsC2SPacket(double radius) implements CustomPacketPayload {
    public static final Type<RequestSilenceTargetsC2SPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "request_silence_targets"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RequestSilenceTargetsC2SPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, RequestSilenceTargetsC2SPacket::radius,
            RequestSilenceTargetsC2SPacket::new
    );

    private static boolean registered = false;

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
