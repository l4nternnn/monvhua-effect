package com.kuilunfuzhe.monvhua.features.glitch.playerglitch;

import com.kuilunfuzhe.monvhua.network.playerglitch.PlayerGlitchPackets;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import java.util.*;

public final class PlayerGlitchServerController {
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static int revision;
    private static int syncTick;
    private static boolean initialized;
    private PlayerGlitchServerController() {}
    public static void initialize() {
        if (initialized) return; initialized = true;
        CommandRegistrationCallback.EVENT.register(PlayerGlitchServerController::register);
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> server.execute(() -> syncWorld(h.getPlayer())));
        ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> STATES.remove(h.getPlayer().getUUID()));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> syncWorld(player));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++syncTick < 20 || STATES.isEmpty()) return;
            syncTick = 0;
            for (State state : List.copyOf(STATES.values())) broadcast(server, state);
        });
    }
    private static void register(CommandDispatcher<CommandSourceStack> d, CommandBuildContext a, Commands.CommandSelection e) {
        var root = Commands.literal("monvhua").requires(s -> s.hasPermission(2));
        var command = Commands.literal("playerglitch");
        command.then(Commands.literal("start")
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(c -> start(c.getSource(), EntityArgument.getPlayer(c, "target")))));
        command.then(Commands.literal("stop")
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(c -> stop(c.getSource(), EntityArgument.getPlayer(c, "target")))));
        var limitCommand = Commands.literal("limit");
        var limitTarget = Commands.argument("target", EntityArgument.player());
        var limitFragments = Commands.argument("fragments", IntegerArgumentType.integer(1, 256));
        var limitOffset = Commands.argument("offset", FloatArgumentType.floatArg(0F, .12F));
        limitOffset.executes(c -> limit(
                c.getSource(),
                EntityArgument.getPlayer(c, "target"),
                IntegerArgumentType.getInteger(c, "fragments"),
                FloatArgumentType.getFloat(c, "offset")
        ));
        limitFragments.then(limitOffset);
        limitTarget.then(limitFragments);
        limitCommand.then(limitTarget);
        command.then(limitCommand);
        root.then(command);
        d.register(root);
    }
    private static int start(CommandSourceStack source, ServerPlayer target) {
        State state = new State(target.getUUID(), true, new Random().nextLong(), 192, .06F, ++revision);
        STATES.put(target.getUUID(), state); broadcast(target.getServer(), state);
        source.sendSuccess(() -> Component.literal("Player glitch enabled for " + target.getName().getString()), true); return 1;
    }
    private static int stop(CommandSourceStack source, ServerPlayer target) {
        STATES.remove(target.getUUID()); broadcast(target.getServer(), new State(target.getUUID(), false, 0L, 1, 0F, ++revision));
        source.sendSuccess(() -> Component.literal("Player glitch disabled for " + target.getName().getString()), true); return 1;
    }
    private static int limit(CommandSourceStack source, ServerPlayer target, int fragments, float offset) {
        State old = STATES.get(target.getUUID());
        if (old == null) { source.sendFailure(Component.literal("Player glitch is not enabled")); return 0; }
        State state = new State(old.target(), true, old.seed(), fragments, offset, ++revision);
        STATES.put(target.getUUID(), state); broadcast(target.getServer(), state); return 1;
    }
    private static void broadcast(net.minecraft.server.MinecraftServer server, State state) {
        if (server == null) return;
        ServerPlayer target = server.getPlayerList().getPlayer(state.target());
        if (target == null) return;
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            if (viewer.level() == target.level() && viewer.distanceToSqr(target) <= 96.0 * 96.0)
                ServerPlayNetworking.send(viewer, new PlayerGlitchPackets.StateS2C(state.target(), state.enabled(), state.seed(), state.maxFragments(), state.maxOffset(), state.revision()));
        }
    }
    private static void syncWorld(ServerPlayer viewer) {
        if (viewer == null) return;
        for (State state : STATES.values()) {
            ServerPlayer target = viewer.getServer() == null ? null : viewer.getServer().getPlayerList().getPlayer(state.target());
            if (target != null && target.level() == viewer.level() && viewer.distanceToSqr(target) <= 96.0 * 96.0)
                ServerPlayNetworking.send(viewer, new PlayerGlitchPackets.StateS2C(state.target(), state.enabled(), state.seed(), state.maxFragments(), state.maxOffset(), state.revision()));
        }
    }
    private record State(UUID target, boolean enabled, long seed, int maxFragments, float maxOffset, int revision) {}
}
