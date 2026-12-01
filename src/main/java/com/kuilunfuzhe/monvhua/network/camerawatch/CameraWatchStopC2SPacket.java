package com.kuilunfuzhe.monvhua.network.camerawatch;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务端：请求停止摄像头观察。
 * 客户端发送空包，请求停止当前正在进行的远程视角观察。
 */
public record CameraWatchStopC2SPacket() implements CustomPacketPayload {
    public static final Type<CameraWatchStopC2SPacket> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "camera_watch_stop"));
    public static final StreamCodec<FriendlyByteBuf, CameraWatchStopC2SPacket> CODEC =
            StreamCodec.unit(new CameraWatchStopC2SPacket());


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