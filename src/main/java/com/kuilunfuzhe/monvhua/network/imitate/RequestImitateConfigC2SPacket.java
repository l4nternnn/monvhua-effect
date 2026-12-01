package com.kuilunfuzhe.monvhua.network.imitate;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RequestImitateConfigC2SPacket() implements CustomPacketPayload {
    public static final Type<RequestImitateConfigC2SPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "request_imitate_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RequestImitateConfigC2SPacket> CODEC = StreamCodec.unit(new RequestImitateConfigC2SPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    private static boolean registered = false;

    public static void register() {
        if (!registered) {
            PayloadTypeRegistry.playC2S().register(ID, CODEC);
            registered = true;
        }
    }
}