package com.kuilunfuzhe.monvhua.network.imitate;

import com.kuilunfuzhe.monvhua.item.config.ImitateConfig;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ImitateConfigS2CPacket(String json) implements CustomPacketPayload {
    public static final Type<ImitateConfigS2CPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "imitate_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ImitateConfigS2CPacket> CODEC = StreamCodec.ofMember(ImitateConfigS2CPacket::write, ImitateConfigS2CPacket::new);

    private ImitateConfigS2CPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readUtf());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(json);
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

    public ImitateConfig getConfig() {
        return ImitateConfig.fromJson(json);
    }
}