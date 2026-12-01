package com.kuilunfuzhe.monvhua.network.gazeguidance;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 -> 客户端：凝视引导焦点状态。
 * 通知客户端当前是否处于凝视聚焦状态，用于切换瞄准/标记模式的 UI 显示。
 */
public record FocusStatusPacket(boolean active) implements CustomPacketPayload {
    public static final Type<FocusStatusPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "focus_status"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FocusStatusPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, FocusStatusPacket::active,
            FocusStatusPacket::new
    );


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
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}