package com.kuilunfuzhe.monvhua.network.gazeguidance;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * 服务端 -> 客户端：粒子特效播放。
 * 服务端指定世界坐标，通知客户端在该位置播放通用粒子视觉效果。
 */
public record ParticlePacket(double x, double y, double z) implements CustomPacketPayload {
    public static final Type<ParticlePacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "particle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ParticlePacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, ParticlePacket::x,
            ByteBufCodecs.DOUBLE, ParticlePacket::y,
            ByteBufCodecs.DOUBLE, ParticlePacket::z,
            ParticlePacket::new
    );
    private static boolean registered = false;

    /**
     * 从 Vec3d 位置构造数据包。
     */
    public ParticlePacket(Vec3 pos) {
        this(pos.x, pos.y, pos.z);
    }

    /**
     * 获取位置向量。
     */
    public Vec3 getPos() {
        return new Vec3(x, y, z);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    /**
     * 注册此数据包到 S2C 负载类型注册表。
     */
    public static void register() {
        if (!registered) {
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}