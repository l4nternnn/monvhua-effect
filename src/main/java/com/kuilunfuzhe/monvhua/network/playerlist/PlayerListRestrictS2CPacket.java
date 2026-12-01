package com.kuilunfuzhe.monvhua.network.playerlist;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 -> 客户端：同步玩家列表限制状态。
 * 当 restricted 为 true 时，客户端处于生存/冒险模式的玩家将无法通过Tab键打开玩家列表。
 */
public record PlayerListRestrictS2CPacket(boolean restricted) implements CustomPacketPayload {
    public static final Type<PlayerListRestrictS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "playerlist_restrict"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerListRestrictS2CPacket> CODEC = StreamCodec.ofMember(
            (packet, buf) -> buf.writeBoolean(packet.restricted),
            buf -> new PlayerListRestrictS2CPacket(buf.readBoolean())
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
            PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}
