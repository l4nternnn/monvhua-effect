package com.kuilunfuzhe.monvhua.network.imitate;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record SilenceTargetsS2CPacket(double radius, List<Entry> entries) implements CustomPacketPayload {
    public static final Type<SilenceTargetsS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "silence_targets"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SilenceTargetsS2CPacket> CODEC = StreamCodec.ofMember(SilenceTargetsS2CPacket::write, SilenceTargetsS2CPacket::new);

    public record Entry(UUID uuid, String name, String tag, double distance) {
    }

    private static boolean registered = false;

    private SilenceTargetsS2CPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readDouble(), readEntries(buf));
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeDouble(radius);
        buf.writeVarInt(entries.size());
        for (Entry entry : entries) {
            buf.writeUUID(entry.uuid());
            buf.writeUtf(entry.name() == null ? "" : entry.name());
            buf.writeUtf(entry.tag() == null ? "" : entry.tag());
            buf.writeDouble(entry.distance());
        }
    }

    private static List<Entry> readEntries(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<Entry> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(new Entry(buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readDouble()));
        }
        return entries;
    }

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
