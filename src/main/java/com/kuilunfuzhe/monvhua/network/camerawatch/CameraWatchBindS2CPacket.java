package com.kuilunfuzhe.monvhua.network.camerawatch;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 -> 客户端：摄像头观察绑定。
 * 服务端通知客户端已成功绑定到指定实体，客户端开始接收该实体的视角更新。
 */
public record CameraWatchBindS2CPacket(int entityId) implements CustomPacketPayload {
    public static final Type<CameraWatchBindS2CPacket> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "camera_watch_bind"));
    public static final StreamCodec<FriendlyByteBuf, CameraWatchBindS2CPacket> CODEC =
            StreamCodec.composite(ByteBufCodecs.INT, CameraWatchBindS2CPacket::entityId, CameraWatchBindS2CPacket::new);

    /**
     * 注册此数据包到 S2C 负载类型注册表。
     */
    private static boolean registered = false;
    public static void register() {
        if (!registered) {
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}