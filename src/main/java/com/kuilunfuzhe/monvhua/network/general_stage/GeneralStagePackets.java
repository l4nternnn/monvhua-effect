package com.kuilunfuzhe.monvhua.network.general_stage;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public final class GeneralStagePackets {
    private GeneralStagePackets() {
    }

    public static void registerC2S() {
        RequestGlobalConfigC2S.register();
        UpdateGlobalConfigC2S.register();
    }

    public static void registerS2C() {
        GlobalConfigS2C.register();
        PlayerStageS2C.register();
    }

    public record GlobalConfigS2C(String json) implements CustomPacketPayload {
        public static final Type<GlobalConfigS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "global_config"));
        public static final StreamCodec<FriendlyByteBuf, GlobalConfigS2C> CODEC =
                StreamCodec.composite(ByteBufCodecs.STRING_UTF8, GlobalConfigS2C::json, GlobalConfigS2C::new);
        private static boolean registered = false;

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

        public record StageConfig(int dailyLimit, int maxMarks, int minScore, int maxScore, int watchRequiredTicks, int markExpireSeconds,
                                  int parrotDailyLimit, int maxActiveParrots,
                                  double uiDrainRate, double watchDrainRate, double regenRate) {
        }
    }

    public record PlayerStageS2C(int stage) implements CustomPacketPayload {
        public static final Type<PlayerStageS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "player_stage"));
        public static final StreamCodec<FriendlyByteBuf, PlayerStageS2C> CODEC =
                StreamCodec.composite(ByteBufCodecs.INT, PlayerStageS2C::stage, PlayerStageS2C::new);
        private static boolean registered = false;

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

    public record RequestGlobalConfigC2S() implements CustomPacketPayload {
        public static final Type<RequestGlobalConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "request_global_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestGlobalConfigC2S> CODEC =
                StreamCodec.unit(new RequestGlobalConfigC2S());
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

    public record UpdateGlobalConfigC2S(int stage, int dailyLimit, int maxMarks, int minScore, int maxScore,
                                        int watchRequiredTicks, int markExpireSeconds, int parrotDailyLimit, int maxActiveParrots,
                                        double uiDrainRate, double watchDrainRate, double regenRate) implements CustomPacketPayload {
        public static final Type<UpdateGlobalConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "update_global_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UpdateGlobalConfigC2S> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeInt(packet.stage);
                    buf.writeInt(packet.dailyLimit);
                    buf.writeInt(packet.maxMarks);
                    buf.writeInt(packet.minScore);
                    buf.writeInt(packet.maxScore);
                    buf.writeInt(packet.watchRequiredTicks);
                    buf.writeInt(packet.markExpireSeconds);
                    buf.writeInt(packet.parrotDailyLimit);
                    buf.writeInt(packet.maxActiveParrots);
                    buf.writeDouble(packet.uiDrainRate);
                    buf.writeDouble(packet.watchDrainRate);
                    buf.writeDouble(packet.regenRate);
                },
                buf -> new UpdateGlobalConfigC2S(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
                        buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readDouble(), buf.readDouble(), buf.readDouble())
        );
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
}
