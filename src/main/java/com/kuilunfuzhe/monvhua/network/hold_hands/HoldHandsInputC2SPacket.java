package com.kuilunfuzhe.monvhua.network.hold_hands;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Untrusted, sequence-checked input samples used only by the hold-pair solver. */
public record HoldHandsInputC2SPacket(long clientTick, int sequence,
                                      boolean forward, boolean backward, boolean left, boolean right,
                                      boolean jump, boolean sneak, boolean sprint, float yaw)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HoldHandsInputC2SPacket> ID =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "hold_hands_input"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HoldHandsInputC2SPacket> CODEC =
            StreamCodec.ofMember(HoldHandsInputC2SPacket::write, HoldHandsInputC2SPacket::new);

    private static boolean registered;

    private HoldHandsInputC2SPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readLong(), buf.readInt(), buf.readBoolean(), buf.readBoolean(),
                buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                buf.readBoolean(), buf.readFloat());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeLong(clientTick);
        buf.writeInt(sequence);
        buf.writeBoolean(forward);
        buf.writeBoolean(backward);
        buf.writeBoolean(left);
        buf.writeBoolean(right);
        buf.writeBoolean(jump);
        buf.writeBoolean(sneak);
        buf.writeBoolean(sprint);
        buf.writeFloat(yaw);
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
