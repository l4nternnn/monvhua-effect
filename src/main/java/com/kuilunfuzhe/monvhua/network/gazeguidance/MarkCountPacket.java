package com.kuilunfuzhe.monvhua.network.gazeguidance;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 -> 客户端：标记数量同步。
 * 服务端通知客户端当前已被标记的实体数量，用于客户端 UI 显示。
 */
public record MarkCountPacket(int count) implements CustomPacketPayload {
    public static final Type<MarkCountPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "mark_count"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MarkCountPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, MarkCountPacket::count,
            MarkCountPacket::new
    );
    /**
     * 注册此数据包到 S2C 负载类型注册表。
     */
    private static boolean registered = false;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        if (!registered) {
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}