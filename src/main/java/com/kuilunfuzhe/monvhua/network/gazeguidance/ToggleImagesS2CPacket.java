package com.kuilunfuzhe.monvhua.network.gazeguidance;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 -> 客户端：图像显示开关。
 * 服务端通知客户端是否启用/禁用图像渲染功能（如标记图标等）。
 */
public record ToggleImagesS2CPacket(boolean enabled) implements CustomPacketPayload {
    public static final Type<ToggleImagesS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "toggle_images"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ToggleImagesS2CPacket> CODEC = StreamCodec.ofMember(
            (packet, buf) -> buf.writeBoolean(packet.enabled),
            buf -> new ToggleImagesS2CPacket(buf.readBoolean())
    );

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

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}