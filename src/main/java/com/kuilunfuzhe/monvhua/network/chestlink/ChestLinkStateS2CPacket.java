package com.kuilunfuzhe.monvhua.network.chestlink;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ChestLinkStateS2CPacket(boolean active, String dimension, int x, int y, int z) implements CustomPacketPayload {
    public static final Type<ChestLinkStateS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "chest_link_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChestLinkStateS2CPacket> CODEC = StreamCodec.ofMember(ChestLinkStateS2CPacket::write, ChestLinkStateS2CPacket::new);
    private ChestLinkStateS2CPacket(RegistryFriendlyByteBuf buf) { this(buf.readBoolean(), buf.readUtf(), buf.readInt(), buf.readInt(), buf.readInt()); }
    private void write(RegistryFriendlyByteBuf buf) { buf.writeBoolean(active); buf.writeUtf(dimension); buf.writeInt(x); buf.writeInt(y); buf.writeInt(z); }
    @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    private static boolean registered;
    public static void register() { if (!registered) { PayloadTypeRegistry.playS2C().register(ID, CODEC); registered = true; } }
}
