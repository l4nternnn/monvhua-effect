package com.kuilunfuzhe.monvhua.network.dissolve;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.features.dissolve.DissolveFeature;
import com.kuilunfuzhe.monvhua.features.dissolve.DissolveProfile;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

public final class DissolvePackets {
    private DissolvePackets() {
    }

    public static void registerS2C() {
        StartS2C.register();
        StopS2C.register();
        FinishS2C.register();
        ConfigS2C.register();
    }

    public static void registerC2S() {
        RequestConfigC2S.register();
        UpdateConfigC2S.register();
    }

    public record StartS2C(UUID targetUuid, int entityId, int elapsedTicks, long seed,
                           DissolveProfile profile) implements CustomPacketPayload {
        public static final Type<StartS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "dissolve_start"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StartS2C> CODEC = StreamCodec.ofMember(StartS2C::write, StartS2C::new);
        private static boolean registered;

        public StartS2C {
            profile = profile == null ? DissolveProfile.DEFAULT : profile;
            elapsedTicks = Math.max(0, elapsedTicks);
        }

        private StartS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readVarInt(), buf.readVarInt(), buf.readLong(), DissolveProfile.read(buf));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(targetUuid);
            buf.writeVarInt(entityId);
            buf.writeVarInt(elapsedTicks);
            buf.writeLong(seed);
            profile.write(buf);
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

    public record StopS2C(UUID targetUuid, int reasonId) implements CustomPacketPayload {
        public static final Type<StopS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "dissolve_stop"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StopS2C> CODEC = StreamCodec.ofMember(StopS2C::write, StopS2C::new);
        private static boolean registered;

        public StopS2C(UUID targetUuid, DissolveFeature.StopReason reason) {
            this(targetUuid, (reason == null ? DissolveFeature.StopReason.CANCELLED : reason).id());
        }

        private StopS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(targetUuid);
            buf.writeVarInt(reasonId);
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

    public record FinishS2C(UUID targetUuid, int entityId) implements CustomPacketPayload {
        public static final Type<FinishS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "dissolve_finish"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FinishS2C> CODEC = StreamCodec.ofMember(FinishS2C::write, FinishS2C::new);
        private static boolean registered;

        private FinishS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(targetUuid);
            buf.writeVarInt(entityId);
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
        public static final Type<ConfigS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "dissolve_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ConfigS2C> CODEC = StreamCodec.ofMember(ConfigS2C::write, ConfigS2C::new);
        private static boolean registered;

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

    public record RequestConfigC2S() implements CustomPacketPayload {
        public static final Type<RequestConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "request_dissolve_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestConfigC2S> CODEC = StreamCodec.unit(new RequestConfigC2S());
        private static boolean registered;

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
        public static final Type<UpdateConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "update_dissolve_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UpdateConfigC2S> CODEC = StreamCodec.ofMember(UpdateConfigC2S::write, UpdateConfigC2S::new);
        private static boolean registered;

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
