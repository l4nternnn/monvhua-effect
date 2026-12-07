package com.kuilunfuzhe.monvhua.features.sidehotbar;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SideHotbarSelection(int slot) implements CustomPacketPayload {
    public static final Type<SideHotbarSelection> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "side_hotbar_selection"));
    public static final StreamCodec<FriendlyByteBuf, SideHotbarSelection> CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, SideHotbarSelection::slot, SideHotbarSelection::new);

    @Override
    public Type<SideHotbarSelection> type() {
        return TYPE;
    }

    static void register() {
        PayloadTypeRegistry.playC2S().register(TYPE, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TYPE, (packet, context) -> {
            // Fabric dispatches play payload receivers on the server thread in packet order.
            var player = context.player();
            if (packet.slot >= 0 && packet.slot < SideHotbar.SIZE
                && SideHotbar.isAvailable(player) && player.isAlive()) {
                SideHotbar.select(player, packet.slot);
                player.resetLastActionTime();
            }
        });
    }
}
