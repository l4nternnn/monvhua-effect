package com.kuilunfuzhe.monvhua.network.gazeguidance;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record MarkedListPacket(List<Entry> entries) implements CustomPacketPayload {
    public static final Type<MarkedListPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "guidance_marked_list"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MarkedListPacket> CODEC = StreamCodec.ofMember(MarkedListPacket::write, MarkedListPacket::new);
    private static boolean registered = false;

    public record Entry(String name, String tag) {
    }

    private MarkedListPacket(RegistryFriendlyByteBuf buf) {
        this(readEntries(buf));
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(entries.size());
        for (Entry entry : entries) {
            buf.writeUtf(entry.name() == null ? "" : entry.name());
            buf.writeUtf(entry.tag() == null ? "" : entry.tag());
        }
    }

    private static List<Entry> readEntries(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<Entry> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(new Entry(buf.readUtf(), buf.readUtf()));
        }
        return entries;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        if (!registered) {
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}
