package com.kuilunfuzhe.monvhua.network.carryentity;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public final class CarryTransformPackets {
	public static final int POSE_PRINCESS = 0;
	public static final int POSE_DRAG = 1;
	public static final int TARGET_POSE = 0;
	public static final int TARGET_VIEW = 1;
	public static final int ACTION_SET = 0;
	public static final int ACTION_ADD = 1;
	public static final int ACTION_RESET = 2;
	private static final int MAX_JSON_LENGTH = 8192;

	private CarryTransformPackets() {
	}

	public static void registerS2C() {
		ConfigS2C.register();
	}

	public static void registerC2S() {
		RequestConfigC2S.register();
		UpdateC2S.register();
	}

	public record ConfigS2C(String json) implements CustomPacketPayload {
		public static final Type<ConfigS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "carry_transform_config"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ConfigS2C> CODEC = StreamCodec.ofMember(ConfigS2C::write, ConfigS2C::new);
		private static boolean registered = false;

		private ConfigS2C(RegistryFriendlyByteBuf buf) {
			this(buf.readUtf(MAX_JSON_LENGTH));
		}

		private void write(RegistryFriendlyByteBuf buf) {
			buf.writeUtf(json, MAX_JSON_LENGTH);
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
		public static final Type<RequestConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "request_carry_transform_config"));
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

	public record UpdateC2S(int poseMode, int target, int action, float x, float y, float z, float pitch, float yaw, float roll) implements CustomPacketPayload {
		public static final Type<UpdateC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "update_carry_transform"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UpdateC2S> CODEC = StreamCodec.ofMember(UpdateC2S::write, UpdateC2S::new);
		private static boolean registered = false;

		private UpdateC2S(RegistryFriendlyByteBuf buf) {
			this(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
		}

		private void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(poseMode);
			buf.writeVarInt(target);
			buf.writeVarInt(action);
			buf.writeFloat(x);
			buf.writeFloat(y);
			buf.writeFloat(z);
			buf.writeFloat(pitch);
			buf.writeFloat(yaw);
			buf.writeFloat(roll);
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
