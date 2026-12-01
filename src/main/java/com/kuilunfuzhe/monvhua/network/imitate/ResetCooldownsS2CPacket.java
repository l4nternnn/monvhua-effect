package com.kuilunfuzhe.monvhua.network.imitate;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ResetCooldownsS2CPacket() implements CustomPacketPayload {
    public static final Type<ResetCooldownsS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "reset_cooldowns"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ResetCooldownsS2CPacket> CODEC = StreamCodec.ofMember(ResetCooldownsS2CPacket::write, ResetCooldownsS2CPacket::new);

    private ResetCooldownsS2CPacket(RegistryFriendlyByteBuf buf) {
        this();
    }

    private void write(RegistryFriendlyByteBuf buf) {
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    private static boolean registered = false;

    public static void register() {
        if (!registered) {
            PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}