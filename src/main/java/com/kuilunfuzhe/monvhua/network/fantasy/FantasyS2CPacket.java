package com.kuilunfuzhe.monvhua.network.fantasy;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record FantasyS2CPacket(String text, int durationTicks, boolean isBurst, boolean isGlitch, String colorCode) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<FantasyS2CPacket> ID =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "fantasy_screen_text"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FantasyS2CPacket> CODEC = StreamCodec.ofMember(
            FantasyS2CPacket::write,
            FantasyS2CPacket::new
    );

    private static boolean registered = false;

    private FantasyS2CPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readUtf(), buf.readInt(), buf.readBoolean(), buf.readBoolean(), buf.readUtf());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(text);
        buf.writeInt(durationTicks);
        buf.writeBoolean(isBurst);
        buf.writeBoolean(isGlitch);
        buf.writeUtf(colorCode);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        if (!registered) {
            PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}