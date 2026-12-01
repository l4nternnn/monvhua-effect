package com.kuilunfuzhe.monvhua.network.injured_and_bleeding;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

public final class InjuredBleedingPackets {
    public static final int MAX_DROPS = 8192;

    private InjuredBleedingPackets() {
    }

    public static void registerS2C() {
        BloodEffectS2C.register();
        ConfigS2C.register();
    }

    public static void registerC2S() {
        RequestConfigC2S.register();
        UpdateConfigC2S.register();
    }

    public record BloodDropData(float angleRadians, float radius,
                                float rotationDegrees, int delayTicks, int flightTicks, int shapeSeed) {
        private BloodDropData(RegistryFriendlyByteBuf buf) {
            this(
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readInt()
            );
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeFloat(angleRadians);
            buf.writeFloat(radius);
            buf.writeFloat(rotationDegrees);
            buf.writeVarInt(delayTicks);
            buf.writeVarInt(flightTicks);
            buf.writeInt(shapeSeed);
        }
    }

    public record BloodEffectS2C(int entityId, double originX, double originY, double originZ,
                                 double emitterOffsetX, double emitterOffsetY, double emitterOffsetZ,
                                 int scale, int fadeTicks, double butterflyChancePercent, double butterflyLifetimeSeconds,
                                 List<BloodDropData> drops) implements CustomPacketPayload {
        public static final Type<BloodEffectS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "injured_bleeding_effect"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BloodEffectS2C> CODEC = StreamCodec.ofMember(BloodEffectS2C::write, BloodEffectS2C::new);
        private static boolean registered = false;

        public BloodEffectS2C {
            drops = List.copyOf(drops.size() > MAX_DROPS ? drops.subList(0, MAX_DROPS) : drops);
        }

        private BloodEffectS2C(RegistryFriendlyByteBuf buf) {
            this(
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    readDrops(buf)
            );
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            buf.writeDouble(originX);
            buf.writeDouble(originY);
            buf.writeDouble(originZ);
            buf.writeDouble(emitterOffsetX);
            buf.writeDouble(emitterOffsetY);
            buf.writeDouble(emitterOffsetZ);
            buf.writeVarInt(scale);
            buf.writeVarInt(fadeTicks);
            buf.writeDouble(butterflyChancePercent);
            buf.writeDouble(butterflyLifetimeSeconds);
            buf.writeVarInt(Math.min(drops.size(), MAX_DROPS));
            for (int i = 0; i < Math.min(drops.size(), MAX_DROPS); i++) {
                drops.get(i).write(buf);
            }
        }

        private static List<BloodDropData> readDrops(RegistryFriendlyByteBuf buf) {
            int count = Math.min(Math.max(0, buf.readVarInt()), MAX_DROPS);
            List<BloodDropData> drops = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                drops.add(new BloodDropData(buf));
            }
            return drops;
        }

        public Vec3 origin() {
            return new Vec3(originX, originY, originZ);
        }

        public Vec3 emitterOffset() {
            return new Vec3(emitterOffsetX, emitterOffsetY, emitterOffsetZ);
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

    public record ConfigS2C(String json) implements CustomPacketPayload {
        public static final Type<ConfigS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "injured_bleeding_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ConfigS2C> CODEC = StreamCodec.ofMember(ConfigS2C::write, ConfigS2C::new);
        private static boolean registered = false;

        private ConfigS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(json);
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

    public record RequestConfigC2S() implements CustomPacketPayload {
        public static final Type<RequestConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "request_injured_bleeding_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestConfigC2S> CODEC = StreamCodec.unit(new RequestConfigC2S());
        private static boolean registered = false;

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record UpdateConfigC2S(String json) implements CustomPacketPayload {
        public static final Type<UpdateConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "update_injured_bleeding_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UpdateConfigC2S> CODEC = StreamCodec.ofMember(UpdateConfigC2S::write, UpdateConfigC2S::new);
        private static boolean registered = false;

        private UpdateConfigC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(json);
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }
}
