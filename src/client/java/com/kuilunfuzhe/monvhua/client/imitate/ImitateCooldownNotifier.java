package com.kuilunfuzhe.monvhua.client.imitate;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ImitateCooldownNotifier {

    private static final ConcurrentHashMap<UUID, Boolean> wasSwitchCooldownActive = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, Boolean> wasSoundWaveCooldownActive = new ConcurrentHashMap<>();

    public static void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;

            UUID uuid = client.player.getUUID();

            checkSwitchCooldownEnd(client, uuid);
            checkSoundWaveCooldownEnd(client, uuid);
        });
    }

    private static void checkSwitchCooldownEnd(Minecraft client, UUID uuid) {
        int remaining = ImitateClientManager.getSwitchCooldownRemaining(uuid);
        boolean wasActive = wasSwitchCooldownActive.getOrDefault(uuid, false);
        boolean isActive = remaining > 0;

        if (wasActive && !isActive) {
            client.player.displayClientMessage(Component.literal("§a模仿魔法冷却结束").withStyle(ChatFormatting.GREEN), true);
        }

        wasSwitchCooldownActive.put(uuid, isActive);
    }

    private static void checkSoundWaveCooldownEnd(Minecraft client, UUID uuid) {
        int remaining = ImitateClientManager.getSoundWaveCooldownRemaining(uuid);
        boolean wasActive = wasSoundWaveCooldownActive.getOrDefault(uuid, false);
        boolean isActive = remaining > 0;

        if (wasActive && !isActive) {
            client.player.displayClientMessage(Component.literal("§b声波震荡冷却结束").withStyle(ChatFormatting.AQUA), true);
        }

        wasSoundWaveCooldownActive.put(uuid, isActive);
    }
}