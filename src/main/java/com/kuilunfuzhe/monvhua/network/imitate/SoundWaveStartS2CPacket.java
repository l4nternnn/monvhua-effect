package com.kuilunfuzhe.monvhua.network.imitate;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SoundWaveStartS2CPacket(double x, double y, double z, double maxRadius) implements CustomPacketPayload {

    public static final Type<SoundWaveStartS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "sound_wave_start"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SoundWaveStartS2CPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, SoundWaveStartS2CPacket::x,
            ByteBufCodecs.DOUBLE, SoundWaveStartS2CPacket::y,
            ByteBufCodecs.DOUBLE, SoundWaveStartS2CPacket::z,
            ByteBufCodecs.DOUBLE, SoundWaveStartS2CPacket::maxRadius,
            SoundWaveStartS2CPacket::new
    );

    private static boolean registered = false;

    public static void register() {
        if (!registered) {
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}