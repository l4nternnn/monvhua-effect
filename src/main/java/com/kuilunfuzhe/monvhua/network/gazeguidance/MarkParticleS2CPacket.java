package com.kuilunfuzhe.monvhua.network.gazeguidance;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * 服务端 -> 客户端：标记粒子特效。
 * 服务端指定世界坐标位置，通知客户端在该位置生成标记相关粒子效果。
 */
public record MarkParticleS2CPacket(Vec3 pos) implements CustomPacketPayload {
    public static final Type<MarkParticleS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "mark_particle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MarkParticleS2CPacket> CODEC = StreamCodec.ofMember(MarkParticleS2CPacket::write, MarkParticleS2CPacket::new);

    /**
     * 从网络缓冲区读取坐标数据构造数据包。
     */
    private MarkParticleS2CPacket(RegistryFriendlyByteBuf buf) {
        this(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
    }

    /**
     * 将坐标数据写入网络缓冲区。
     */
    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeDouble(pos.x);
        buf.writeDouble(pos.y);
        buf.writeDouble(pos.z);
    }


    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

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
}