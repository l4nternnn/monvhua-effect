package com.kuilunfuzhe.monvhua.network.openback;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务端：携带实体请求。
 * 客户端发送目标实体 ID，请求将该实体背起/携带。
 */
public record CarryEntityPayload(int entityId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CarryEntityPayload> ID =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "carry_entity"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CarryEntityPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.INT, CarryEntityPayload::entityId, CarryEntityPayload::new);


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

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}