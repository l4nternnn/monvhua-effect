package com.kuilunfuzhe.monvhua.features.dissolve.server;

import com.kuilunfuzhe.monvhua.features.dissolve.DissolveFeature;
import com.kuilunfuzhe.monvhua.features.dissolve.DissolveConfig;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class DissolveCommand {
    private DissolveCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
                                CommandBuildContext registryAccess,
                                Commands.CommandSelection environment) {
        dispatcher.register(Commands.literal("monvhua-dissolve_消散")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(context -> start(context.getSource(), EntityArgument.getPlayer(context, "target"),
                                DissolveConfig.getInstance().durationTicks()))
                        .then(Commands.argument("durationTicks", IntegerArgumentType.integer(1, 20 * 60))
                                .executes(context -> start(context.getSource(),
                                        EntityArgument.getPlayer(context, "target"),
                                        IntegerArgumentType.getInteger(context, "durationTicks")))))
                .then(Commands.literal("stop")
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(context -> stop(context.getSource(), EntityArgument.getPlayer(context, "target"))))));
    }

    private static int start(CommandSourceStack source, ServerPlayer target, int durationTicks) {
        var profile = DissolveConfig.getInstance().toProfileWithDurationTicks(durationTicks);
        if (!DissolveFeature.start(target, profile)) {
            source.sendFailure(Component.literal("无法开始消散效果: " + target.getName().getString()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("已开始消散: " + target.getName().getString()
                + " (" + durationTicks + " ticks)"), true);
        return 1;
    }

    private static int stop(CommandSourceStack source, ServerPlayer target) {
        DissolveFeature.stop(target.getUUID(), DissolveFeature.StopReason.CANCELLED);
        source.sendSuccess(() -> Component.literal("已停止消散: " + target.getName().getString()), true);
        return 1;
    }
}
