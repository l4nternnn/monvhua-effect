package com.kuilunfuzhe.monvhua.network.camerawatch;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 -> 客户端：摄像头观察解绑。
 * 服务端通知客户端观察会话已结束（目标断开、死亡或主动取消），客户端应停止渲染远程视角。
 */
public record CameraWatchUnbindS2CPacket() implements CustomPacketPayload {
    public static final Type<CameraWatchUnbindS2CPacket> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "camera_watch_unbind"));
    public static final StreamCodec<FriendlyByteBuf, CameraWatchUnbindS2CPacket> CODEC =
            StreamCodec.unit(new CameraWatchUnbindS2CPacket());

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