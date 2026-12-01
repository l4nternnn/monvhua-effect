package com.kuilunfuzhe.monvhua.features.bodypose.network;

import com.kuilunfuzhe.monvhua.config.BodyPoseDefaultsConfig;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record UpdateBodyPoseDefaultsC2SPacket(boolean slimModel, String poseMode) implements CustomPacketPayload {
    public static final Type<UpdateBodyPoseDefaultsC2SPacket> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "update_body_pose_defaults"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateBodyPoseDefaultsC2SPacket> CODEC =
            StreamCodec.ofMember(UpdateBodyPoseDefaultsC2SPacket::write, UpdateBodyPoseDefaultsC2SPacket::new);

    private static boolean registered = false;

    public UpdateBodyPoseDefaultsC2SPacket {
        poseMode = BodyPoseDefaultsConfig.normalizePoseMode(poseMode);
    }

    private UpdateBodyPoseDefaultsC2SPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readBoolean(), buf.readUtf());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(this.slimModel);
        buf.writeUtf(this.poseMode);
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
