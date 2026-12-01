package com.kuilunfuzhe.monvhua.features.glitch;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

public final class GlitchPlaneCommand {
       private static ServerLevel world(CommandSourceStack source) { return source.getLevel(); }
    private static int create(CommandSourceStack source, String name, BlockPos from, BlockPos to) { var p = GlitchPlaneManager.create(world(source), name, from, to); if (p.isEmpty()) { source.sendFailure(Component.literal("Invalid glitch plane: use a unique [a-zA-Z0-9_-] name, one fixed axis, non-zero sides, and <= 64x64.")); return 0; } GlitchPlaneManager.broadcast(world(source)); source.sendSuccess(() -> Component.literal("Created glitch plane " + name), true); return 1; }
    private static int setEnabled(CommandSourceStack s, String n, boolean enabled) { return update(s,n,p -> p.withEnabled(enabled), enabled ? "Started " : "Stopped "); }
    private static int density(CommandSourceStack s, String n, float v) { return update(s,n,p -> p.withDensity(v), "Updated density for "); }
    private static int rate(CommandSourceStack s, String n, int v) { return update(s,n,p -> p.withRefreshTicks(v), "Updated rate for "); }
    private static int seed(CommandSourceStack s, String n, long v) { return update(s,n,p -> p.withSeed(v), "Updated seed for "); }
    private static int update(CommandSourceStack s, String n, java.util.function.UnaryOperator<GlitchPlane> op, String ok) { if (GlitchPlaneManager.update(world(s),n,op).isEmpty()) { s.sendFailure(Component.literal("Unknown glitch plane: " + n)); return 0; } GlitchPlaneManager.broadcast(world(s)); s.sendSuccess(() -> Component.literal(ok + n), true); return 1; }
    private static int remove(CommandSourceStack s, String n) { if (GlitchPlaneManager.remove(world(s),n).isEmpty()) { s.sendFailure(Component.literal("Unknown glitch plane: " + n)); return 0; } GlitchPlaneManager.broadcast(world(s)); s.sendSuccess(() -> Component.literal("Removed glitch plane " + n), true); return 1; }
    private static int list(CommandSourceStack s) { var planes = GlitchPlaneManager.all(world(s)); s.sendSuccess(() -> Component.literal(planes.isEmpty() ? "No glitch planes in this dimension." : "Glitch planes: " + String.join(", ", planes.stream().map(p -> p.name() + (p.enabled() ? " (on)" : " (off)")).toList())), false); return planes.size(); }

    private GlitchPlaneCommand() {}
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext access, Commands.CommandSelection environment) {
        var root = Commands.literal("monvhua")
                .requires(source -> source.hasPermission(2));
        var glitch = Commands.literal("glitch");

        glitch.then(Commands.literal("create")
                .then(Commands.argument("name", StringArgumentType.word())
                        .then(Commands.argument("from", BlockPosArgument.blockPos())
                                .then(Commands.argument("to", BlockPosArgument.blockPos())
                                        .executes(c -> create(
                                                c.getSource(),
                                                StringArgumentType.getString(c, "name"),
                                                BlockPosArgument.getLoadedBlockPos(c, "from"),
                                                BlockPosArgument.getLoadedBlockPos(c, "to")
                                        ))))));
        glitch.then(Commands.literal("start")
                .then(Commands.argument("name", StringArgumentType.word())
                        .executes(c -> setEnabled(c.getSource(), StringArgumentType.getString(c, "name"), true))));
        glitch.then(Commands.literal("stop")
                .then(Commands.argument("name", StringArgumentType.word())
                        .executes(c -> setEnabled(c.getSource(), StringArgumentType.getString(c, "name"), false))));
        glitch.then(Commands.literal("remove")
                .then(Commands.argument("name", StringArgumentType.word())
                        .executes(c -> remove(c.getSource(), StringArgumentType.getString(c, "name")))));
        glitch.then(Commands.literal("list").executes(c -> list(c.getSource())));

        var set = Commands.literal("set");
        set.then(Commands.argument("name", StringArgumentType.word())
                .then(Commands.literal("density")
                        .then(Commands.argument("value", FloatArgumentType.floatArg(0F, 1F))
                                .executes(c -> density(c.getSource(), StringArgumentType.getString(c, "name"),
                                        FloatArgumentType.getFloat(c, "value")))))
                .then(Commands.literal("rate")
                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1, 20))
                                .executes(c -> rate(c.getSource(), StringArgumentType.getString(c, "name"),
                                        IntegerArgumentType.getInteger(c, "ticks")))))
                .then(Commands.literal("seed")
                        .then(Commands.argument("value", LongArgumentType.longArg())
                                .executes(c -> seed(c.getSource(), StringArgumentType.getString(c, "name"),
                                        LongArgumentType.getLong(c, "value"))))));
        glitch.then(set);
        root.then(glitch);
        dispatcher.register(root);
    }
 }
