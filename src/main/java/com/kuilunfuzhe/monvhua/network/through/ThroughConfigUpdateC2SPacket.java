package com.kuilunfuzhe.monvhua.network.through;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务端：隐身配置更新。
 * 客户端将修改后的隐身功能配置以 JSON 字符串形式发送给服务端保存。
 */
public record ThroughConfigUpdateC2SPacket(String json) implements CustomPacketPayload {
    public static final Type<ThroughConfigUpdateC2SPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "secrecy_config_update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ThroughConfigUpdateC2SPacket> CODEC = StreamCodec.ofMember(ThroughConfigUpdateC2SPacket::write, ThroughConfigUpdateC2SPacket::new);

    /**
     * 从网络缓冲区读取 JSON 字符串构造数据包。
     */
    private ThroughConfigUpdateC2SPacket(RegistryFriendlyByteBuf buf) {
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
     * 注册此数据包到 C2S 负载类型注册表。
     */
    public static void register() {
        if (!registered) {
            PayloadTypeRegistry.playC2S().register(ID, CODEC);
            registered = true;
        }
    }
}
