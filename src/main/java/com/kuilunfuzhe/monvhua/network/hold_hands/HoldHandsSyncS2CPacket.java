package com.kuilunfuzhe.monvhua.network.hold_hands;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record HoldHandsSyncS2CPacket(int entityId, boolean active, long sequence, int role, int handSide, int partnerId,
                                     float defaultDistance, float holdBodyYaw,
                                     float sharedHandX, float sharedHandY, float sharedHandZ,
                                     long serverTick, float velocityX, float velocityY, float velocityZ,
                                     float tension, float relativeDistance, float relativeSpeed) implements CustomPacketPayload {
    public static final int HAND_LEFT = 0;
    public static final int HAND_RIGHT = 1;
    public static final int ROLE_ACTIVE = 0;
    public static final int ROLE_PASSIVE = 1;
    public static final int NO_PARTNER = -1;

    public static final CustomPacketPayload.Type<HoldHandsSyncS2CPacket> ID =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "hold_hands_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HoldHandsSyncS2CPacket> CODEC =
            StreamCodec.ofMember(HoldHandsSyncS2CPacket::write, HoldHandsSyncS2CPacket::new);

    private static boolean registered;

    private HoldHandsSyncS2CPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readInt(), buf.readBoolean(), buf.readLong(), buf.readInt(), buf.readInt(), buf.readInt(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readLong(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeBoolean(active);
        buf.writeLong(sequence);
        buf.writeInt(role);
        buf.writeInt(handSide);
        buf.writeInt(partnerId);
        buf.writeFloat(defaultDistance);
        buf.writeFloat(holdBodyYaw);
        buf.writeFloat(sharedHandX);
        buf.writeFloat(sharedHandY);
        buf.writeFloat(sharedHandZ);
        buf.writeLong(serverTick);
        buf.writeFloat(velocityX);
        buf.writeFloat(velocityY);
        buf.writeFloat(velocityZ);
        buf.writeFloat(tension);
        buf.writeFloat(relativeDistance);
        buf.writeFloat(relativeSpeed);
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
