package com.kuilunfuzhe.monvhua.network.imitate;

import com.kuilunfuzhe.monvhua.features.imitate.ImitateManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record AreaImitateSelectPacket(String roleName, double centerX, double centerY, double centerZ, double radius) implements CustomPacketPayload {

    public static final Type<AreaImitateSelectPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "area_imitate_select"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AreaImitateSelectPacket> CODEC =
            StreamCodec.ofMember(AreaImitateSelectPacket::write, AreaImitateSelectPacket::new);

    private AreaImitateSelectPacket(RegistryFriendlyByteBuf buf) {
        this(buf.readUtf(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(roleName);
        buf.writeDouble(centerX);
        buf.writeDouble(centerY);
        buf.writeDouble(centerZ);
        buf.writeDouble(radius);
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
                String roleName = packet.roleName;
                double centerX = packet.centerX;
                double centerY = packet.centerY;
                double centerZ = packet.centerZ;
                double radius = packet.radius;

                ImitateManager.setAreaImitate(player, roleName, centerX, centerY, centerZ, radius);
                Component coloredName = ImitateManager.getColoredRoleName(roleName);
                player.displayClientMessage(Component.literal("§a已开始区域模仿: ").append(coloredName).append(Component.literal(" §a范围: " + radius + "格")), true);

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