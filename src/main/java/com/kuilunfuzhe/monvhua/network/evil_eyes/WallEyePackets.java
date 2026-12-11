package com.kuilunfuzhe.monvhua.network.evil_eyes;

import com.kuilunfuzhe.monvhua.features.evil_eyes.WallEyeSurface;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

public final class WallEyePackets {
    private static boolean registered;
    private WallEyePackets() {}

    public static void register() {
        if (registered) return;
        registered = true;
        WallEyeJournalPackets.register();
        PayloadTypeRegistry.playS2C().register(Visible.ID, Visible.CODEC);
        PayloadTypeRegistry.playS2C().register(Parasite.ID, Parasite.CODEC);
        PayloadTypeRegistry.playS2C().register(Prepare.ID, Prepare.CODEC);
        PayloadTypeRegistry.playS2C().register(Start.ID, Start.CODEC);
        PayloadTypeRegistry.playC2S().register(Ready.ID, Ready.CODEC);
        PayloadTypeRegistry.playC2S().register(Place.ID, Place.CODEC);
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", path));
    }

    public record Parasite(ResourceLocation dimension, UUID host, int mask, boolean resonant, boolean owned)
            implements CustomPacketPayload {
        public static final Type<Parasite> ID = id("wall_eye_parasite");
        public static final StreamCodec<RegistryFriendlyByteBuf, Parasite> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeResourceLocation(packet.dimension);
                    buf.writeUUID(packet.host);
                    buf.writeByte(packet.mask);
                    buf.writeBoolean(packet.resonant);
                    buf.writeBoolean(packet.owned);
                },
                buf -> new Parasite(buf.readResourceLocation(), buf.readUUID(), buf.readUnsignedByte(),
                        buf.readBoolean(), buf.readBoolean()));
        @Override public Type<Parasite> type() { return ID; }
    }

    public record Visible(ResourceLocation dimension, UUID eye, WallEyeSurface surface, boolean owned) implements CustomPacketPayload {
        public static final Type<Visible> ID = id("wall_eye_visible_v2");
        public static final StreamCodec<RegistryFriendlyByteBuf, Visible> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeResourceLocation(packet.dimension);
                    buf.writeUUID(packet.eye);
                    buf.writeBoolean(packet.owned);
                    buf.writeBoolean(packet.surface != null);
                    if (packet.surface != null) {
                        buf.writeBlockPos(packet.surface.block());
                        buf.writeEnum(packet.surface.face());
                    }
                },
                buf -> {
                    ResourceLocation dimension = buf.readResourceLocation();
                    UUID eye = buf.readUUID();
                    boolean owned = buf.readBoolean();
                    WallEyeSurface surface = buf.readBoolean()
                            ? new WallEyeSurface(buf.readBlockPos(), buf.readEnum(Direction.class)) : null;
                    return new Visible(dimension, eye, surface, owned);
                });
        @Override public Type<Visible> type() { return ID; }
    }

    public record Place(BlockPos block, Direction face) implements CustomPacketPayload {
        public static final Type<Place> ID = id("wall_eye_place");
        public static final StreamCodec<RegistryFriendlyByteBuf, Place> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeBlockPos(packet.block);
                    buf.writeEnum(packet.face);
                },
                buf -> new Place(buf.readBlockPos(), buf.readEnum(Direction.class)));
        @Override public Type<Place> type() { return ID; }
    }

    public record Prepare(UUID request, ResourceLocation dimension, Vec3 camera) implements CustomPacketPayload {
        public static final Type<Prepare> ID = id("wall_eye_prepare");
        public static final StreamCodec<RegistryFriendlyByteBuf, Prepare> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeUUID(packet.request);
                    buf.writeResourceLocation(packet.dimension);
                    Vec3.STREAM_CODEC.encode(buf, packet.camera);
                },
                buf -> new Prepare(buf.readUUID(), buf.readResourceLocation(), Vec3.STREAM_CODEC.decode(buf)));
        @Override public Type<Prepare> type() { return ID; }
    }

    public record Ready(UUID request, boolean loaded) implements CustomPacketPayload {
        public static final Type<Ready> ID = id("wall_eye_ready");
        public static final StreamCodec<RegistryFriendlyByteBuf, Ready> CODEC = StreamCodec.ofMember(
                (packet, buf) -> { buf.writeUUID(packet.request); buf.writeBoolean(packet.loaded); },
                buf -> new Ready(buf.readUUID(), buf.readBoolean()));
        @Override public Type<Ready> type() { return ID; }
    }

    public record Start(Vec3 camera, float yaw, float pitch) implements CustomPacketPayload {
        public static final Type<Start> ID = id("wall_eye_start");
        public static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    Vec3.STREAM_CODEC.encode(buf, packet.camera);
                    buf.writeFloat(packet.yaw);
                    buf.writeFloat(packet.pitch);
                },
                buf -> new Start(Vec3.STREAM_CODEC.decode(buf), buf.readFloat(), buf.readFloat()));
        @Override public Type<Start> type() { return ID; }
    }
}
