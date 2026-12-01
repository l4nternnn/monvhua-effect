package com.kuilunfuzhe.monvhua.features.dissolve.server;

import com.kuilunfuzhe.monvhua.features.dissolve.DissolveFeature;
import com.kuilunfuzhe.monvhua.features.dissolve.DissolveConfig;
import com.kuilunfuzhe.monvhua.features.dissolve.DissolveLock;
import com.kuilunfuzhe.monvhua.features.dissolve.DissolveProfile;
import com.kuilunfuzhe.monvhua.network.dissolve.DissolvePackets;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DissolveServerController {
    private static final Map<UUID, ServerDissolveState> STATES = new ConcurrentHashMap<>();
    private static final Random RANDOM = new Random();
    private static MinecraftServer activeServer;
    private static boolean initialized;

    private DissolveServerController() {
    }

    public static void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        ServerTickEvents.END_SERVER_TICK.register(DissolveServerController::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                server.execute(() -> syncAllTo(handler.getPlayer())));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                stop(handler.getPlayer().getUUID(), DissolveFeature.StopReason.DISCONNECT));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
            if (isDissolving(player.getUUID())) {
                stop(player.getUUID(), DissolveFeature.StopReason.WORLD_CHANGE);
            }
            syncAllTo(player);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) {
                stop(player.getUUID(), DissolveFeature.StopReason.DEATH);
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(DissolvePackets.RequestConfigC2S.ID, (packet, context) ->
                context.server().execute(() -> syncConfigTo(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(DissolvePackets.UpdateConfigC2S.ID, (packet, context) ->
                context.server().execute(() -> updateConfig(context.player(), packet.json())));
        CommandRegistrationCallback.EVENT.register(DissolveCommand::register);
    }

    public static boolean start(ServerPlayer target, DissolveProfile profile) {
        if (target == null || !target.isAlive()) {
            return false;
        }
        activeServer = target.getServer();
        UUID uuid = target.getUUID();
        stop(uuid, DissolveFeature.StopReason.CANCELLED);
        DissolveProfile cleanProfile = profile == null ? DissolveProfile.DEFAULT : profile;
        ServerDissolveState state = new ServerDissolveState(
                uuid,
                target.getId(),
                cleanProfile,
                RANDOM.nextLong(),
                0,
                target.position()
        );
        STATES.put(uuid, state);
        DissolveLock.lock(uuid);
        broadcastStart(target.getServer(), state);
        return true;
    }

    public static void stop(UUID targetUuid, DissolveFeature.StopReason reason) {
        if (targetUuid == null) {
            return;
        }
        ServerDissolveState removed = STATES.remove(targetUuid);
        DissolveLock.unlock(targetUuid);
        if (removed != null) {
            broadcastStop(removed, reason);
        }
    }

    public static boolean isDissolving(UUID targetUuid) {
        return targetUuid != null && STATES.containsKey(targetUuid);
    }

    public static void syncConfigTo(ServerPlayer player) {
        if (player != null) {
            ServerPlayNetworking.send(player, new DissolvePackets.ConfigS2C(DissolveConfig.getInstance().toJson()));
        }
    }

    private static void updateConfig(ServerPlayer player, String json) {
        if (player == null || (!player.hasPermissions(2) && !player.isCreative())) {
            return;
        }
        DissolveConfig config = DissolveConfig.fromJson(json);
        DissolveConfig.setInstance(config);
        if (player.getServer() != null) {
            DissolvePackets.ConfigS2C sync = new DissolvePackets.ConfigS2C(config.toJson());
            for (ServerPlayer target : player.getServer().getPlayerList().getPlayers()) {
                ServerPlayNetworking.send(target, sync);
            }
        }
        player.displayClientMessage(Component.literal("§aDissolve config updated"), true);
    }

    private static void tick(MinecraftServer server) {
        activeServer = server;
        if (STATES.isEmpty()) {
            return;
        }
        for (ServerDissolveState state : new ArrayList<>(STATES.values())) {
            ServerPlayer target = server.getPlayerList().getPlayer(state.targetUuid());
            if (target == null || !target.isAlive()) {
                stop(state.targetUuid(), DissolveFeature.StopReason.DEATH);
                continue;
            }
            if (state.profile().freezeTarget()) {
                target.setDeltaMovement(Vec3.ZERO);
                target.teleportTo(state.anchor().x, state.anchor().y, state.anchor().z);
            }
            int nextElapsed = state.elapsedTicks() + 1;
            if (nextElapsed >= state.profile().durationTicks()) {
                finish(server, target, state);
            } else {
                STATES.put(state.targetUuid(), state.withElapsedTicks(nextElapsed));
            }
        }
    }

    private static void finish(MinecraftServer server, ServerPlayer target, ServerDissolveState state) {
        STATES.remove(state.targetUuid());
        DissolveLock.unlock(state.targetUuid());
        broadcastFinish(server, state.targetUuid(), target.getId());
        if (target.isAlive() && target.level() instanceof ServerLevel world) {
            target.hurtServer(world, target.damageSources().magic(), Float.MAX_VALUE);
            if (target.isAlive()) {
                target.kill(world);
            }
        }
    }

    private static void syncAllTo(ServerPlayer receiver) {
        MinecraftServer server = receiver.getServer();
        if (server == null || STATES.isEmpty()) {
            return;
        }
        for (ServerDissolveState state : STATES.values()) {
            ServerPlayer target = server.getPlayerList().getPlayer(state.targetUuid());
            if (target != null && target.isAlive()) {
                ServerPlayNetworking.send(receiver, toStartPacket(state.withEntityId(target.getId())));
            }
        }
    }

    private static void broadcastStart(MinecraftServer server, ServerDissolveState state) {
        if (server == null) {
            return;
        }
        DissolvePackets.StartS2C packet = toStartPacket(state);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, packet);
        }
    }

    private static DissolvePackets.StartS2C toStartPacket(ServerDissolveState state) {
        return new DissolvePackets.StartS2C(
                state.targetUuid(),
                state.entityId(),
                state.elapsedTicks(),
                state.seed(),
                state.profile()
        );
    }

    private static void broadcastStop(ServerDissolveState state, DissolveFeature.StopReason reason) {
        MinecraftServer server = activeServer;
        if (server == null) {
            return;
        }
        DissolvePackets.StopS2C packet = new DissolvePackets.StopS2C(state.targetUuid(), reason);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, packet);
        }
    }

    private static void broadcastFinish(MinecraftServer server, UUID targetUuid, int entityId) {
        DissolvePackets.FinishS2C packet = new DissolvePackets.FinishS2C(targetUuid, entityId);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, packet);
        }
    }

    private record ServerDissolveState(UUID targetUuid, int entityId, DissolveProfile profile,
                                       long seed, int elapsedTicks, Vec3 anchor) {
        ServerDissolveState withElapsedTicks(int elapsedTicks) {
            return new ServerDissolveState(targetUuid, entityId, profile, seed, elapsedTicks, anchor);
        }

        ServerDissolveState withEntityId(int entityId) {
            return new ServerDissolveState(targetUuid, entityId, profile, seed, elapsedTicks, anchor);
        }
    }
}
