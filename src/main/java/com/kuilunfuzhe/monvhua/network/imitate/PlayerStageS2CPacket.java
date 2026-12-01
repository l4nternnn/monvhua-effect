package com.kuilunfuzhe.monvhua.network.imitate;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PlayerStageS2CPacket(int stage) implements CustomPacketPayload {

    public static final Type<PlayerStageS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "player_stage_imitate"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerStageS2CPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, PlayerStageS2CPacket::stage,
            PlayerStageS2CPacket::new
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
