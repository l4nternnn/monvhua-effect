package com.kuilunfuzhe.monvhua.network.camerawatch;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

/**
 * 客户端 -> 服务端：请求开始摄像头观察。
 * 客户端发送目标玩家的 UUID，请求观察该玩家视角。
 */
public record CameraWatchStartC2SPacket(UUID targetUuid) implements CustomPacketPayload {
    public static final Type<CameraWatchStartC2SPacket> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "camera_watch_start"));
    public static final StreamCodec<FriendlyByteBuf, CameraWatchStartC2SPacket> CODEC =
            StreamCodec.composite(UUIDUtil.STREAM_CODEC, CameraWatchStartC2SPacket::targetUuid, CameraWatchStartC2SPacket::new);


    private static boolean registered = false;

    /**
     * 注册此数据包到 C2S 负载类型注册表。
     */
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