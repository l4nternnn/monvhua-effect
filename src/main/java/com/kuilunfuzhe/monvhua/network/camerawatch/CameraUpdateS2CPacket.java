package com.kuilunfuzhe.monvhua.network.camerawatch;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * 服务端 -> 客户端：摄像头观察位置更新。
 * 服务端将绑定实体的当前位置和视角同步给客户端，用于客户端渲染远程观察画面。
 */
public record CameraUpdateS2CPacket(Vec3 pos, float yaw, float pitch) implements CustomPacketPayload {
    public static final Type<CameraUpdateS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "camera_update"));
    public static final StreamCodec<FriendlyByteBuf, CameraUpdateS2CPacket> CODEC = StreamCodec.composite(
            Vec3.STREAM_CODEC, CameraUpdateS2CPacket::pos,
            ByteBufCodecs.FLOAT, CameraUpdateS2CPacket::yaw,
            ByteBufCodecs.FLOAT, CameraUpdateS2CPacket::pitch,
            CameraUpdateS2CPacket::new
    );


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
    public Type<? extends CustomPacketPayload> type() { return ID; }
}