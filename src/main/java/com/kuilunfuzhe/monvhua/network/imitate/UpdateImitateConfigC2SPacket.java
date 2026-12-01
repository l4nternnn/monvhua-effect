package com.kuilunfuzhe.monvhua.network.imitate;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record UpdateImitateConfigC2SPacket(String json) implements CustomPacketPayload {
    public static final Type<UpdateImitateConfigC2SPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "update_imitate_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateImitateConfigC2SPacket> CODEC = StreamCodec.ofMember(UpdateImitateConfigC2SPacket::write, UpdateImitateConfigC2SPacket::new);

    private UpdateImitateConfigC2SPacket(RegistryFriendlyByteBuf buf) {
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
            PayloadTypeRegistry.playC2S().register(ID, CODEC);
            registered = true;
        }
    }
}