package com.kuilunfuzhe.monvhua.network.commandpanel;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Display-only snapshot of the recipient, never a panel configuration upload. */
public record PanelStatusS2C(long sessionId, int requestSeq, String roleTag, boolean hasTarget, String tags, String username, boolean hasScore, int score,
        float health, float maximum, float absorption, boolean dead, String heartType,
        boolean hardcore, boolean regenerating) implements CustomPacketPayload {
    private static boolean registered;
    public static final Type<PanelStatusS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "panel_status"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PanelStatusS2C> CODEC = StreamCodec.ofMember(
        (p, b) -> {
            b.writeVarLong(p.sessionId); b.writeVarInt(p.requestSeq); b.writeUtf(p.roleTag, 64); b.writeBoolean(p.hasTarget); b.writeUtf(p.tags, 8192); b.writeUtf(p.username, 64);
            b.writeBoolean(p.hasScore); b.writeInt(p.score);
            b.writeFloat(p.health); b.writeFloat(p.maximum); b.writeFloat(p.absorption);
            b.writeBoolean(p.dead); b.writeUtf(p.heartType, 32);
            b.writeBoolean(p.hardcore); b.writeBoolean(p.regenerating);
        }, b -> new PanelStatusS2C(b.readVarLong(), b.readVarInt(), b.readUtf(64), b.readBoolean(), b.readUtf(8192), b.readUtf(64), b.readBoolean(),
            b.readInt(), b.readFloat(), b.readFloat(), b.readFloat(), b.readBoolean(),
            b.readUtf(32), b.readBoolean(), b.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type() { return ID; }

    public static void register() {
        if (!registered) {
            PayloadTypeRegistry.playS2C().register(ID, CODEC);
            registered = true;
        }
    }
}
