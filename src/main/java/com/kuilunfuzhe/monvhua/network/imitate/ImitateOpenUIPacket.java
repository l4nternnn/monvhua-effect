package com.kuilunfuzhe.monvhua.network.imitate;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ImitateOpenUIPacket(int witchStage) implements CustomPacketPayload {

    public static final Type<ImitateOpenUIPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "imitate_open_ui"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ImitateOpenUIPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, ImitateOpenUIPacket::witchStage,
            ImitateOpenUIPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    private static boolean registered = false;

    public static void register() {
        if (!registered) {
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}
