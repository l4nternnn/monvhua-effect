package com.kuilunfuzhe.monvhua.features.activity;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public final class UiActivityBubbleCommand {
    private static final String COMMAND = "monvhua-bubble-size";
    private static final String STYLE_COMMAND = "monvhua-bubble-style";

    private UiActivityBubbleCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(COMMAND)
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument(
                                "multiplier",
                                FloatArgumentType.floatArg(
                                        UiActivityBubbleSize.MIN_MULTIPLIER,
                                        UiActivityBubbleSize.MAX_MULTIPLIER
                                )
                        )
                        .executes(context -> setMultiplier(
                                context.getSource(),
                                FloatArgumentType.getFloat(context, "multiplier")
                        )))
                .then(Commands.literal("reset")
                        .executes(context -> setMultiplier(
                                context.getSource(),
                                UiActivityBubbleSize.DEFAULT_MULTIPLIER
                        ))));
        dispatcher.register(Commands.literal(STYLE_COMMAND)
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("pixel")
                        .executes(context -> setStyle(context.getSource(), UiActivityBubbleStyle.PIXEL)))
                .then(Commands.literal("default")
                        .executes(context -> setStyle(context.getSource(), UiActivityBubbleStyle.DEFAULT)))
                .then(Commands.literal("reset")
                        .executes(context -> setStyle(context.getSource(), UiActivityBubbleStyle.DEFAULT))));
    }

    private static int setMultiplier(CommandSourceStack source, float multiplier) {
        float sanitized = UiActivityBubbleSize.sanitize(multiplier);
        UiActivityBubbleSizeStore.get(source.getServer()).setMultiplier(sanitized);
        UiActivityServer.broadcastBubbleSize(source.getServer(), sanitized);
        source.sendSuccess(
                () -> Component.literal(String.format(Locale.ROOT, "气泡尺寸倍率已设置为 %.2f", sanitized)),
                true
        );
        return 1;
    }

    private static int setStyle(CommandSourceStack source, UiActivityBubbleStyle style) {
        UiActivityBubbleStyleStore.get(source.getServer()).setStyle(style);
        UiActivityServer.broadcastBubbleStyle(source.getServer(), style);
        source.sendSuccess(() -> Component.literal("Activity bubble style set to "
                + style.name().toLowerCase(Locale.ROOT)), true);
        return 1;
    }
}
