package com.kuilunfuzhe.monvhua.network.imitate;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ImitateSyncS2CPacket(String roleName, long endTime, long switchCooldownEnd, long soundWaveCooldownEnd) implements CustomPacketPayload {
    public static final Type<ImitateSyncS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "imitate_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ImitateSyncS2CPacket> CODEC = StreamCodec.ofMember(ImitateSyncS2CPacket::write, ImitateSyncS2CPacket::new);

    private ImitateSyncS2CPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readUtf(), buf.readLong(), buf.readLong(), buf.readLong());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(roleName != null ? roleName : "");
        buf.writeLong(endTime);
        buf.writeLong(switchCooldownEnd);
        buf.writeLong(soundWaveCooldownEnd);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    private static boolean registered = false;

    public static void register() {
        if (!registered) {
            PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}