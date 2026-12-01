package com.kuilunfuzhe.monvhua.network.imitate;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

public record SilenceEffectS2CPacket(UUID targetUUID, int durationSeconds) implements CustomPacketPayload {
    public static final Type<SilenceEffectS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "silence_effect"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SilenceEffectS2CPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.map(UUID::fromString, UUID::toString), SilenceEffectS2CPacket::targetUUID,
            ByteBufCodecs.VAR_INT, SilenceEffectS2CPacket::durationSeconds,
            SilenceEffectS2CPacket::new
    );

    private static boolean registered = false;

    public static void register() {
        if (!registered) {
            PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}