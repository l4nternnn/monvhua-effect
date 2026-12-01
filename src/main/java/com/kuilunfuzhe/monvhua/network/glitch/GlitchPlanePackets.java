package com.kuilunfuzhe.monvhua.network.glitch;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.features.glitch.GlitchPlane;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class GlitchPlanePackets {
    private GlitchPlanePackets() {}
    public static void registerS2C() { FullSyncS2C.register(); }
    public record FullSyncS2C(List<GlitchPlane> planes) implements CustomPacketPayload {
        public static final Type<FullSyncS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "glitch_plane_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FullSyncS2C> CODEC = StreamCodec.ofMember(FullSyncS2C::write, FullSyncS2C::new);
        private static boolean registered;
        public FullSyncS2C { planes = List.copyOf(planes == null ? List.of() : planes); }
        private FullSyncS2C(RegistryFriendlyByteBuf buf) { this(readPlanes(buf)); }
        private void write(RegistryFriendlyByteBuf buf) { buf.writeVarInt(planes.size()); for (GlitchPlane p : planes) writePlane(buf, p); }
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
        public static void register() { if (!registered) { PayloadTypeRegistry.playS2C().register(ID, CODEC); registered = true; } }
    }
    private static List<GlitchPlane> readPlanes(RegistryFriendlyByteBuf buf) { int n = Math.min(buf.readVarInt(), 64); List<GlitchPlane> result = new ArrayList<>(n); for (int i=0;i<n;i++) result.add(readPlane(buf)); return result; }
    private static GlitchPlane readPlane(RegistryFriendlyByteBuf b) { return new GlitchPlane(b.readUUID(), b.readUtf(48), GlitchPlane.Axis.values()[Math.clamp(b.readByte(), 0, 2)], BlockPos.of(b.readLong()), BlockPos.of(b.readLong()), b.readBoolean(), b.readLong(), Math.clamp(b.readFloat(), 0F, 1F), Math.clamp(b.readVarInt(), 1, 20)); }
    private static void writePlane(RegistryFriendlyByteBuf b, GlitchPlane p) { b.writeUUID(p.id()); b.writeUtf(p.name(), 48); b.writeByte(p.normal().ordinal()); b.writeLong(p.min().asLong()); b.writeLong(p.max().asLong()); b.writeBoolean(p.enabled()); b.writeLong(p.seed()); b.writeFloat(p.density()); b.writeVarInt(p.refreshTicks()); }
}
