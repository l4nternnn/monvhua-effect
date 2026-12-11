package com.kuilunfuzhe.monvhua.features.magicrefill;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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

public final class MagicRefill {
    private record Runtime(PlayerTracker tracker, RefillConfig config) {}

    private static final Map<MinecraftServer, Runtime> SERVERS = new IdentityHashMap<>();

    public static void initialize() {
        var mod = FabricLoader.getInstance().getModContainer("monvhua").orElseThrow();
        ResourceManagerHelper.registerBuiltinResourcePack(
                ResourceLocation.fromNamespaceAndPath("monvhua", "magic-refill"), mod, ResourcePackActivationType.DEFAULT_ENABLED);
        RefillPackets.register();
        ServerPlayNetworking.registerGlobalReceiver(RefillPackets.Request.TYPE, (request, context) ->
                context.server().execute(() -> {
                    var runtime = SERVERS.get(context.server());
                    if (runtime != null && context.server().getPlayerList().getPlayer(context.player().getUUID()) == context.player()) {
                        runtime.config().handle(context.player(), request);
                    }
                }));
        ServerLifecycleEvents.SERVER_STARTED.register(MagicRefill::start);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            var runtime = SERVERS.get(server);
            if (success && runtime != null) {
                runtime.tracker().setPhoneEnabled(PhoneMessaging.available(server));
                runtime.config().reload();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            var runtime = SERVERS.remove(server);
            if (runtime != null) {
                runtime.config().close();
                runtime.tracker().report();
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            var state = tracker(server);
            if (state != null) {
                state.add(handler.getPlayer());
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var state = tracker(server);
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
            if (entity instanceof ItemEntity item) {
                var server = world.getServer();
                server.execute(() -> {
                    var state = tracker(server);
                    if (state != null && state.hasRules() && !item.isRemoved()) RefillRules.discardDrop(item);
                });
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            var state = tracker(server);
            if (state != null) {
                state.tick();
            }
        });
    }

    private static void start(MinecraftServer server) {
        var tracker = new PlayerTracker();
        var config = new RefillConfig(server, tracker);
        SERVERS.put(server, new Runtime(tracker, config));
        tracker.setPhoneEnabled(PhoneMessaging.available(server));
        server.getPlayerList().getPlayers().forEach(tracker::add);
        config.load();
    }

    static void cleanLoadedDrops(MinecraftServer server, PlayerTracker tracker) {
        if (!tracker.hasRules()) return;
        for (var world : server.getAllLevels()) {
            for (var entity : world.getAllEntities()) {
                if (entity instanceof ItemEntity item) {
                    RefillRules.discardDrop(item);
                }
            }
        }
    }

    static void stopLegacyRefills(MinecraftServer server) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "schedule clear manosaba:holding_check");
    }

    private static PlayerTracker tracker(MinecraftServer server) {
        var runtime = SERVERS.get(server);
        return runtime == null ? null : runtime.tracker();
    }

    private static PlayerTracker state(ServerPlayer player) {
        var server = player.getServer();
        return server != null && server.isSameThread() ? tracker(server) : null;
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
        if (item.level() instanceof ServerLevel world && world.getServer().isSameThread()) {
            var state = tracker(world.getServer());
            if (state != null && state.hasRules()) RefillRules.discardDrop(item);
        }
    }

    public static boolean openPhone(ServerPlayer player) {
        var state = state(player);
        if (state == null || !state.phoneEnabled()) {
            return false;
        }
        state.openPhone(player);
        return true;
    }

    public static boolean handles(ResourceLocation id) {
        return PhoneMessaging.handles(id);
    }

    public static void handle(ServerPlayer player, ServerboundCustomClickActionPacket packet, int receivedTick) {
        var state = state(player);
        if (state != null && state.phoneEnabled()) {
            state.dialog(player, packet, receivedTick);
        }
    }
}
