package com.kuilunfuzhe.monvhua.network.through;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 -> 客户端：隐身配置数据同步。
 * 服务端将当前玩家的隐身功能配置以 JSON 字符串形式发送给客户端。
 */
public record ThroughConfigS2CPacket(String json) implements CustomPacketPayload {
    public static final Type<ThroughConfigS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "secrecy_config_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ThroughConfigS2CPacket> CODEC = StreamCodec.ofMember(ThroughConfigS2CPacket::write, ThroughConfigS2CPacket::new);

    /**
     * 从网络缓冲区读取 JSON 字符串构造数据包。
     */
    private ThroughConfigS2CPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readUtf());
    }

    /**
     * 将 JSON 字符串写入网络缓冲区。
     */
    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(json);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    private static boolean registered = false;

    /**
     * 注册此数据包到 S2C 负载类型注册表。
     */
    public static void register() {
        if (!registered) {
            PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}
