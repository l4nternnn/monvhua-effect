package com.kuilunfuzhe.monvhua.network.openback;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务端：打开其他实体背包。
 * 客户端发送目标实体 ID，请求打开该实体的背包界面（如玩家、可驮运实体等）。
 */
public record OpenOtherInventoryPayload(int targetEntityId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenOtherInventoryPayload> ID =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "open_other_inv"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenOtherInventoryPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, OpenOtherInventoryPayload::targetEntityId,
                    OpenOtherInventoryPayload::new
            );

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