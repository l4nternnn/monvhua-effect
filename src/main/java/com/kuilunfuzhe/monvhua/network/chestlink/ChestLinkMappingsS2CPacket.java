package com.kuilunfuzhe.monvhua.network.chestlink;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;

public record ChestLinkMappingsS2CPacket(boolean replace, List<Entry> entries) implements CustomPacketPayload {
    public record Entry(String targetDimension, int targetX, int targetY, int targetZ,
                        String sourceDimension, int sourceX, int sourceY, int sourceZ) {}

    public static final Type<ChestLinkMappingsS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "chest_link_mappings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChestLinkMappingsS2CPacket> CODEC = StreamCodec.ofMember(ChestLinkMappingsS2CPacket::write, ChestLinkMappingsS2CPacket::new);

    private ChestLinkMappingsS2CPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readBoolean(), readEntries(buf));
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(replace);
        buf.writeVarInt(entries.size());
        for (Entry entry : entries) {
            buf.writeUtf(entry.targetDimension()); buf.writeInt(entry.targetX()); buf.writeInt(entry.targetY()); buf.writeInt(entry.targetZ());
            buf.writeUtf(entry.sourceDimension()); buf.writeInt(entry.sourceX()); buf.writeInt(entry.sourceY()); buf.writeInt(entry.sourceZ());
        }
    }

    private static List<Entry> readEntries(RegistryFriendlyByteBuf buf) {
        int count = Math.min(buf.readVarInt(), 128);
        List<Entry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            entries.add(new Entry(buf.readUtf(), buf.readInt(), buf.readInt(), buf.readInt(),
                    buf.readUtf(), buf.readInt(), buf.readInt(), buf.readInt()));
        }
        return entries;
    }

    @Override public Type<? extends CustomPacketPayload> type() { return ID; }

    private static boolean registered;
    public static void register() {
        if (!registered) {
            PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}
