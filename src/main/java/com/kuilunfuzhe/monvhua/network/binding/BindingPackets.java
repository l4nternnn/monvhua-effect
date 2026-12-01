package com.kuilunfuzhe.monvhua.network.binding;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

public final class BindingPackets {
    private BindingPackets() {
    }

    public static void registerC2S() {
        AdjustLengthC2S.register();
        StruggleC2S.register();
    }

    public static void registerS2C() {
        StateS2C.register();
    }

    public record AdjustLengthC2S(int direction) implements CustomPacketPayload {
        public static final Type<AdjustLengthC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "binding_adjust_length"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AdjustLengthC2S> CODEC = StreamCodec.ofMember(AdjustLengthC2S::write, AdjustLengthC2S::new);
        private static boolean registered = false;

        private AdjustLengthC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeInt(direction);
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

    public record StruggleC2S() implements CustomPacketPayload {
        public static final Type<StruggleC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "binding_struggle"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StruggleC2S> CODEC = StreamCodec.unit(new StruggleC2S());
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

    public record StateS2C(UUID holderUuid, UUID targetUuid, int holderId, int targetId, double length, boolean active) implements CustomPacketPayload {
        public static final Type<StateS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "binding_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StateS2C> CODEC = StreamCodec.ofMember(StateS2C::write, StateS2C::new);
        private static boolean registered = false;

        private StateS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readUUID(), buf.readInt(), buf.readInt(), buf.readDouble(), buf.readBoolean());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(holderUuid);
            buf.writeUUID(targetUuid);
            buf.writeInt(holderId);
            buf.writeInt(targetId);
            buf.writeDouble(length);
            buf.writeBoolean(active);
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
}
