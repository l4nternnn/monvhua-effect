package com.kuilunfuzhe.monvhua.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class SafeClientNetworking {
    public static boolean send(CustomPacketPayload payload) {
        if (payload == null || payload.type() == null) return false;
        try {
            if (!ClientPlayNetworking.canSend(payload.type())) return false;
            ClientPlayNetworking.send(payload);
            return true;
        } catch (IllegalArgumentException | IllegalStateException ignored) {
            return false;
        }
    }

    private SafeClientNetworking() {
    }
}
