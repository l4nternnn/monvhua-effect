package com.kuilunfuzhe.monvhua.network.gazeguidance;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务端：右键动作通知。
 * 客户端发送右键按下/松开信号，用于触发或取消凝视引导的相关技能。
 */
public record RightClickActionPacket(boolean start) implements CustomPacketPayload {
    public static final Type<RightClickActionPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "rightclick"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RightClickActionPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, RightClickActionPacket::start,
            RightClickActionPacket::new
    );
    /**
     * 注册此数据包到 C2S 负载类型注册表。
     */
    private static boolean registered = false;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        if (!registered) {
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(ID, CODEC);
            registered = true;
        }
    }
}