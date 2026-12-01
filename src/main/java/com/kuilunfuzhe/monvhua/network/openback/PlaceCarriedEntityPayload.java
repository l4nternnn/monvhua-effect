package com.kuilunfuzhe.monvhua.network.openback;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务端：放下携带实体请求。
 * 客户端发送空包，请求将当前背起的实体放下到世界中。
 */
public record PlaceCarriedEntityPayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PlaceCarriedEntityPayload> ID =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "place_carried_entity"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlaceCarriedEntityPayload> CODEC =
            StreamCodec.unit(new PlaceCarriedEntityPayload());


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