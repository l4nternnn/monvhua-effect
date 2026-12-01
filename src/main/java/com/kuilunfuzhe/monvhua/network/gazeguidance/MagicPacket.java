package com.kuilunfuzhe.monvhua.network.gazeguidance;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务端：魔法触发请求。
 * 客户端发送目标实体的 entityId，请求对该实体施放魔法/技能。
 */
public record MagicPacket(int entityId) implements CustomPacketPayload {
    public static final Type<MagicPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "magic"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MagicPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, MagicPacket::entityId,
            MagicPacket::new
    );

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