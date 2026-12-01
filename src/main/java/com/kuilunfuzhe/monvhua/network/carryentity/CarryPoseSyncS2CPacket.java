package com.kuilunfuzhe.monvhua.network.carryentity;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CarryPoseSyncS2CPacket(int entityId, int pose, int partnerId) implements CustomPacketPayload {
	public static final int POSE_NONE = 0;
	public static final int POSE_CARRIER = 1;
	public static final int POSE_CARRIED = 2;
	public static final int POSE_BUCKET_CARRIER = 3;
	public static final int POSE_CARRIED_DRAG = 4;

	public static final CustomPacketPayload.Type<CarryPoseSyncS2CPacket> ID =
		new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "carry_pose_sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CarryPoseSyncS2CPacket> CODEC =
		StreamCodec.composite(
			ByteBufCodecs.INT, CarryPoseSyncS2CPacket::entityId,
			ByteBufCodecs.INT, CarryPoseSyncS2CPacket::pose,
			ByteBufCodecs.INT, CarryPoseSyncS2CPacket::partnerId,
			CarryPoseSyncS2CPacket::new
		);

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
