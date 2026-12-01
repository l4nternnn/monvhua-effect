package com.kuilunfuzhe.monvhua.features.kl1;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import java.util.IdentityHashMap;
import java.util.Map;

public final class Kl1Integration {
    private static final Map<MinecraftServer, Kl1Players> SERVERS = new IdentityHashMap<>();

    public static void initialize() {
        var mod = FabricLoader.getInstance().getModContainer("monvhua").orElseThrow();
        ResourceManagerHelper.registerBuiltinResourcePack(
                ResourceLocation.fromNamespaceAndPath("monvhua", "kl1-integration"), mod, ResourcePackActivationType.DEFAULT_ENABLED);
        ServerLifecycleEvents.SERVER_STARTED.register(Kl1Integration::reload);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (success) {
                reload(server);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            var state = SERVERS.remove(server);
            if (state != null) {
                state.report();
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            var state = SERVERS.get(server);
            if (state != null) {
                state.add(handler.getPlayer());
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var state = SERVERS.get(server);
            if (state != null) {
                state.remove(handler.getPlayer().getUUID());
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, player, alive) -> {
            var state = state(player);
            if (state != null) {
                state.remove(player.getUUID());
                state.add(player);
            }
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof ItemEntity item && SERVERS.containsKey(world.getServer())) {
                MagicReplacements.discardDrop(item);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            var state = SERVERS.get(server);
            if (state != null) {
                state.tick();
            }
        });
    }

    private static void reload(MinecraftServer server) {
        var rules = MagicReplacements.load(server);
        var previous = SERVERS.remove(server);
        if (previous != null) {
            previous.report();
        }
        if (rules.isEmpty()) {
            return;
        }
        var state = new Kl1Players(rules);
        SERVERS.put(server, state);
        server.getPlayerList().getPlayers().forEach(state::add);
        for (var world : server.getAllLevels()) {
            for (var entity : world.getAllEntities()) {
                if (entity instanceof ItemEntity item) {
                    MagicReplacements.discardDrop(item);
                }
            }
        }
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "schedule clear manosaba:holding_check");
    }

    private static Kl1Players state(ServerPlayer player) {
        var server = player.getServer();
        return server != null && server.isSameThread() ? SERVERS.get(server) : null;
    }

    public static void inventoryChanged(ServerPlayer player) {
        var state = state(player);
        if (state != null) {
            state.changed(player);
        }
    }

    public static void tagsChanged(ServerPlayer player) {
        var state = state(player);
        if (state != null) {
            state.tagsChanged(player);
        }
    }

    public static void itemStackChanged(ItemEntity item) {
        if (item.level() instanceof ServerLevel world && world.getServer().isSameThread()
                && SERVERS.containsKey(world.getServer())) {
            MagicReplacements.discardDrop(item);
        }
    }

    public static boolean openPhone(ServerPlayer player) {
        var state = state(player);
        if (state == null) {
            return false;
        }
        state.openPhone(player);
        return true;
    }

    public static boolean handles(ResourceLocation id) {
        return Kl1Communications.handles(id);
    }

    public static void handle(ServerPlayer player, ServerboundCustomClickActionPacket packet, int receivedTick) {
        var state = state(player);
        if (state != null) {
            state.dialog(player, packet, receivedTick);
        }
    }
}
