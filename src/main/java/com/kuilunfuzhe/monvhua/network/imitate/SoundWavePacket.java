package com.kuilunfuzhe.monvhua.network.imitate;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SoundWavePacket() implements CustomPacketPayload {

    public static final Type<SoundWavePacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "trigger_sound_wave"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SoundWavePacket> CODEC = StreamCodec.unit(new SoundWavePacket());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    private static boolean registered = false;

    public static void register() {
        if (!registered) {
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(ID, CODEC);
            registered = true;
        }
    }

    public static void registerHandler() {
        ServerPlayNetworking.registerGlobalReceiver(ID, (packet, context) -> {
            context.server().execute(() -> {
                SoundWaveEffect.execute(context.player());
            });
        });
    }
}