package com.kuilunfuzhe.monvhua.network.through;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 -> 客户端：隐秘/穿墙状态同步。
 * 服务端通知客户端当前是否隐身、是否应启用客户端 noClip、是否锁定穿墙输入及锁定视角。
 */
public record ThroughStateS2CPacket(
        /** 是否处于隐身状态 */
        boolean invisible,
        /** 客户端是否应开启 noClip（穿墙尝试或穿墙锁定时为 true） */
        boolean phaseNoClip,
        /** 是否处于进入墙体后的穿墙锁定状态 */
        boolean phaseLocked,
        /** 是否处于松开使用键/被沉默后的墙内滞留状态 */
        boolean phaseStalled,
        /** 穿墙锁定时固定的水平视角 */
        float lockedYaw,
        /** 穿墙锁定时固定的俯仰视角 */
        float lockedPitch,
        /** 穿墙状态下使用的水平移动速度 */
        double phaseSpeedMultiplier,
        /** 渐隐动画剩余刻数（tick），用于客户端控制透明度过渡 */
        int fadeOutTicks
) implements CustomPacketPayload {
    public static final Type<ThroughStateS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "secrecy_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ThroughStateS2CPacket> CODEC = StreamCodec.ofMember(ThroughStateS2CPacket::write, ThroughStateS2CPacket::new);

    /**
     * 从网络缓冲区读取状态数据构造数据包。
     */
    private ThroughStateS2CPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readFloat(), buf.readFloat(), buf.readDouble(), buf.readVarInt());
    }

    /**
     * 将状态数据写入网络缓冲区。
     */
    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(invisible);
        buf.writeBoolean(phaseNoClip);
        buf.writeBoolean(phaseLocked);
        buf.writeBoolean(phaseStalled);
        buf.writeFloat(lockedYaw);
        buf.writeFloat(lockedPitch);
        buf.writeDouble(phaseSpeedMultiplier);
        buf.writeVarInt(fadeOutTicks);
    }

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
