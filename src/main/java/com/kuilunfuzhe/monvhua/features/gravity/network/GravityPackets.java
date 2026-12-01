package com.kuilunfuzhe.monvhua.features.gravity.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

public final class GravityPackets {
    private GravityPackets() {
    }

    public static void registerC2S() {
        AdjustGravityC2S.register();
        SelectBlocksC2S.register();
        DebugAreaActionC2S.register();
        SurfaceLookC2S.register();
        RequestConfigC2S.register();
        UpdateConfigC2S.register();
    }

    public static void registerS2C() {
        AreaGravityS2C.register();
        ClearAreaGravityS2C.register();
        EntityGravityS2C.register();
        ConfigS2C.register();
        EnergyS2C.register();
        LogicModeS2C.register();
        SurfaceGravityS2C.register();
        SurfaceLookS2C.register();
        ExtractPoseS2C.register();
        QuakeHintS2C.register();
    }

    public record AdjustGravityC2S(int entityId, double gravity) implements CustomPacketPayload {
        public static final Type<AdjustGravityC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "adjust_gravity"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AdjustGravityC2S> CODEC = StreamCodec.ofMember(AdjustGravityC2S::write, AdjustGravityC2S::new);
        private static boolean registered = false;

        private AdjustGravityC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readInt(), buf.readDouble());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeInt(entityId);
            buf.writeDouble(gravity);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record SelectBlocksC2S(BlockPos center) implements CustomPacketPayload {
        public static final Type<SelectBlocksC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "select_gravity_blocks"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SelectBlocksC2S> CODEC = StreamCodec.ofMember(SelectBlocksC2S::write, SelectBlocksC2S::new);
        private static boolean registered = false;

        private SelectBlocksC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readBlockPos());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(center);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record DebugAreaActionC2S(int action, BlockPos center, int shape, int half, int sizeX, int sizeY, int sizeZ, int ticks, double gravity) implements CustomPacketPayload {
        public static final Type<DebugAreaActionC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "debug_area_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, DebugAreaActionC2S> CODEC = StreamCodec.ofMember(DebugAreaActionC2S::write, DebugAreaActionC2S::new);
        private static boolean registered = false;

        private DebugAreaActionC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readInt(), buf.readBlockPos(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readDouble());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeInt(action);
            buf.writeBlockPos(center);
            buf.writeInt(shape);
            buf.writeInt(half);
            buf.writeInt(sizeX);
            buf.writeInt(sizeY);
            buf.writeInt(sizeZ);
            buf.writeInt(ticks);
            buf.writeDouble(gravity);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record AreaGravityS2C(UUID id, BlockPos center, int shape, int half, int sizeX, int sizeY, int sizeZ, int ticks, double gravity) implements CustomPacketPayload {
        public static final Type<AreaGravityS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "area_gravity"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AreaGravityS2C> CODEC = StreamCodec.ofMember(AreaGravityS2C::write, AreaGravityS2C::new);
        private static boolean registered = false;

        private AreaGravityS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readBlockPos(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readDouble());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeBlockPos(center);
            buf.writeInt(shape);
            buf.writeInt(half);
            buf.writeInt(sizeX);
            buf.writeInt(sizeY);
            buf.writeInt(sizeZ);
            buf.writeInt(ticks);
            buf.writeDouble(gravity);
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

    public record ClearAreaGravityS2C(UUID id, BlockPos center, int extent, boolean all) implements CustomPacketPayload {
        public static final Type<ClearAreaGravityS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "clear_area_gravity"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ClearAreaGravityS2C> CODEC = StreamCodec.ofMember(ClearAreaGravityS2C::write, ClearAreaGravityS2C::new);
        private static boolean registered = false;

        private ClearAreaGravityS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readBlockPos(), buf.readInt(), buf.readBoolean());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeBlockPos(center);
            buf.writeInt(extent);
            buf.writeBoolean(all);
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

    public record EntityGravityS2C(int entityId, int ticks, double force, double directionX, double directionY, double directionZ) implements CustomPacketPayload {
        public static final Type<EntityGravityS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "entity_gravity_effect"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EntityGravityS2C> CODEC = StreamCodec.ofMember(EntityGravityS2C::write, EntityGravityS2C::new);
        private static boolean registered = false;

        private EntityGravityS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readInt(), buf.readInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeInt(entityId);
            buf.writeInt(ticks);
            buf.writeDouble(force);
            buf.writeDouble(directionX);
            buf.writeDouble(directionY);
            buf.writeDouble(directionZ);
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

    public record ConfigS2C(String json) implements CustomPacketPayload {
        public static final Type<ConfigS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "gravity_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ConfigS2C> CODEC = StreamCodec.ofMember(ConfigS2C::write, ConfigS2C::new);
        private static boolean registered = false;

        private ConfigS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(json);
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

    public record EnergyS2C(double energy, double maxEnergy) implements CustomPacketPayload {
        public static final Type<EnergyS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "gravity_energy"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EnergyS2C> CODEC = StreamCodec.ofMember(EnergyS2C::write, EnergyS2C::new);
        private static boolean registered = false;

        private EnergyS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readDouble(), buf.readDouble());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeDouble(energy);
            buf.writeDouble(maxEnergy);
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

    public record LogicModeS2C(boolean surfaceMode) implements CustomPacketPayload {
        public static final Type<LogicModeS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "gravity_logic_mode"));
        public static final StreamCodec<RegistryFriendlyByteBuf, LogicModeS2C> CODEC = StreamCodec.ofMember(LogicModeS2C::write, LogicModeS2C::new);
        private static boolean registered = false;

        private LogicModeS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readBoolean());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBoolean(surfaceMode);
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

    public record SurfaceGravityS2C(
            int entityId,
            int directionOrdinal,
            double anchorX,
            double anchorY,
            double anchorZ,
            float localYaw,
            float localPitch
    ) implements CustomPacketPayload {
        public static final Type<SurfaceGravityS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "surface_gravity"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SurfaceGravityS2C> CODEC = StreamCodec.ofMember(SurfaceGravityS2C::write, SurfaceGravityS2C::new);
        private static boolean registered = false;

        private SurfaceGravityS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readInt(), buf.readInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeInt(entityId);
            buf.writeInt(directionOrdinal);
            buf.writeDouble(anchorX);
            buf.writeDouble(anchorY);
            buf.writeDouble(anchorZ);
            buf.writeFloat(localYaw);
            buf.writeFloat(localPitch);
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

    public record SurfaceLookS2C(int entityId, float localYaw, float localPitch) implements CustomPacketPayload {
        public static final Type<SurfaceLookS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "surface_gravity_look_s2c"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SurfaceLookS2C> CODEC = StreamCodec.ofMember(SurfaceLookS2C::write, SurfaceLookS2C::new);
        private static boolean registered = false;

        private SurfaceLookS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readInt(), buf.readFloat(), buf.readFloat());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeInt(entityId);
            buf.writeFloat(localYaw);
            buf.writeFloat(localPitch);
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

    public record ExtractPoseS2C(int entityId, int ticks) implements CustomPacketPayload {
        public static final Type<ExtractPoseS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "gravity_extract_pose"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ExtractPoseS2C> CODEC = StreamCodec.ofMember(ExtractPoseS2C::write, ExtractPoseS2C::new);
        private static boolean registered = false;

        private ExtractPoseS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readInt(), buf.readInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeInt(entityId);
            buf.writeInt(ticks);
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

    public record QuakeHintS2C(String direction, int ticks) implements CustomPacketPayload {
        public static final Type<QuakeHintS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "gravity_quake_hint"));
        public static final StreamCodec<RegistryFriendlyByteBuf, QuakeHintS2C> CODEC = StreamCodec.ofMember(QuakeHintS2C::write, QuakeHintS2C::new);
        private static boolean registered = false;

        private QuakeHintS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf(), buf.readInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(direction);
            buf.writeInt(ticks);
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

    public record RequestConfigC2S() implements CustomPacketPayload {
        public static final Type<RequestConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "request_gravity_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestConfigC2S> CODEC = StreamCodec.unit(new RequestConfigC2S());
        private static boolean registered = false;

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record SurfaceLookC2S(float localYaw, float localPitch) implements CustomPacketPayload {
        public static final Type<SurfaceLookC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "surface_gravity_look"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SurfaceLookC2S> CODEC = StreamCodec.ofMember(SurfaceLookC2S::write, SurfaceLookC2S::new);
        private static boolean registered = false;

        private SurfaceLookC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readFloat(), buf.readFloat());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeFloat(localYaw);
            buf.writeFloat(localPitch);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record UpdateConfigC2S(String json) implements CustomPacketPayload {
        public static final Type<UpdateConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "update_gravity_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UpdateConfigC2S> CODEC = StreamCodec.ofMember(UpdateConfigC2S::write, UpdateConfigC2S::new);
        private static boolean registered = false;

        private UpdateConfigC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(json);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }
}
