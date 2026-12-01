package com.kuilunfuzhe.monvhua.network.imitate;

import com.kuilunfuzhe.monvhua.features.imitate.ImitateManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record ImitateSelectPacket(String roleName) implements CustomPacketPayload {

    public static final Type<ImitateSelectPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "imitate_select"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ImitateSelectPacket> CODEC =
            StreamCodec.ofMember(ImitateSelectPacket::write, ImitateSelectPacket::new);

    private ImitateSelectPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readUtf());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(roleName);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    private static boolean registered = false;

    public static void register() {
        if (!registered) {
            net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(ID, CODEC);
            registered = true;
        }
    }

    public static void registerHandler() {
        ServerPlayNetworking.registerGlobalReceiver(ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayer player = context.player();
                String roleName = packet.roleName();

                if ("cancel".equals(roleName)) {
                    ImitateManager.clearImitate(player);
                    player.displayClientMessage(Component.literal("§a已取消模仿"), true);
                } else if ("reset".equals(roleName)) {
                    ImitateManager.clearImitate(player);
                    player.displayClientMessage(Component.literal("§e已重置模仿效果"), true);
                } else {
                    ImitateManager.setImitate(player, roleName);
                    Component coloredName = ImitateManager.getColoredRoleName(roleName);
                    player.displayClientMessage(Component.literal("§a已开始模仿: ").append(coloredName), true);
                }

                syncToClient(player);
            });
        });
    }

    private static void syncToClient(ServerPlayer player) {
        String roleName = ImitateManager.getImitateName(player);
        long endTime = 0;
        long switchCooldownEnd = 0;
        long soundWaveCooldownEnd = 0;

        if (roleName != null) {
            endTime = ImitateManager.getImitateEndTime(player.getUUID());
        }

        switchCooldownEnd = ImitateManager.getSwitchCooldownEndTime(player.getUUID());
        soundWaveCooldownEnd = ImitateManager.getSoundWaveCooldownEndTime(player.getUUID());

        ServerPlayNetworking.send(player, new ImitateSyncS2CPacket(roleName, endTime, switchCooldownEnd, soundWaveCooldownEnd));
    }
}