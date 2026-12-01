package com.kuilunfuzhe.monvhua.network.gazeguidance;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 -> 客户端：凝视引导配置同步。
 * 服务端将当前玩家的凝视引导配置以 JSON 字符串形式发送给客户端。
 */
public record SyncConfigS2CPacket(String json) implements CustomPacketPayload {
    public static final Type<SyncConfigS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "sync_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncConfigS2CPacket> CODEC = StreamCodec.ofMember(SyncConfigS2CPacket::write, SyncConfigS2CPacket::new);

    /**
     * 从网络缓冲区读取 JSON 字符串构造数据包。
     */
    private SyncConfigS2CPacket(RegistryFriendlyByteBuf buf) {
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