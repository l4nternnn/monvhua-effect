package com.kuilunfuzhe.monvhua.network.through;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务端：请求隐身配置。
 * 客户端初始化时发送此空包，向服务端请求当前玩家的隐身功能配置数据。
 */
public record RequestThroughConfigC2SPacket() implements CustomPacketPayload {
    public static final Type<RequestThroughConfigC2SPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "request_secrecy_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RequestThroughConfigC2SPacket> CODEC = StreamCodec.unit(new RequestThroughConfigC2SPacket());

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
