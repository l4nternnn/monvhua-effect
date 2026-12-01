package com.kuilunfuzhe.monvhua.command;

import com.kuilunfuzhe.monvhua.features.action.ActionConfig;
import com.kuilunfuzhe.monvhua.features.action.ActionEngine;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public class ActionCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
                                CommandBuildContext registryAccess,
                                Commands.CommandSelection environment) {
        dispatcher.register(actionRoot("monvhua-action_动作"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> actionRoot(String name) {
        return Commands.literal(name)
                .requires(source -> source.hasPermission(2))
                .then(reloadCommand("reload_重载"))
                .then(listCommand("list_列表"))
                .then(triggerCommand("trigger_触发"))
                .then(setEnabledCommand("enable_启用", true))
                .then(setEnabledCommand("disable_禁用", false));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> reloadCommand(String name) {
        return Commands.literal(name)
                .executes(ctx -> {
                    ActionEngine.reloadConfig();
                    ctx.getSource().sendSystemMessage(Component.literal("§a动作配置已重载"));
                    return 1;
                });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> listCommand(String name) {
        return Commands.literal(name)
                .executes(ctx -> {
                    ActionConfig cfg = ActionEngine.getConfig();
                    if (cfg == null || cfg.actions.isEmpty()) {
                        ctx.getSource().sendSystemMessage(Component.literal("§e没有已注册的动作"));
                        return 1;
                    }
                    ctx.getSource().sendSystemMessage(Component.literal("§6===== 动作列表 ====="));
                    for (ActionConfig.ActionDef def : cfg.actions) {
                        String status = def.enabled ? "§a[启用]" : "§c[禁用]";
                        ctx.getSource().sendSystemMessage(Component.literal(
                                status + " §e" + def.id + " §7- " + def.name + " §8[" + def.actionType + "]"));
                    }
                    return 1;
                });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> triggerCommand(String name) {
        return Commands.literal(name)
                .then(Commands.argument("id", StringArgumentType.string())
                        .suggests((ctx, builder) -> {
                            ActionConfig cfg = ActionEngine.getConfig();
                            if (cfg != null) {
                                return SharedSuggestionProvider.suggest(
                                        cfg.getEnabled().stream().map(a -> a.id).collect(Collectors.toList()),
                                        builder);
                            }
                            return builder.buildFuture();
                        })
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    ActionEngine.triggerManually(id, target);
                                    ctx.getSource().sendSystemMessage(
                                            Component.literal("§a对 " + target.getName().getString() + " 触发动作: " + id));
                                    return 1;
                                }))
                        .executes(ctx -> {
                            String id = StringArgumentType.getString(ctx, "id");
                            ServerPlayer self = ctx.getSource().getPlayer();
                            if (self == null) {
                                ctx.getSource().sendSystemMessage(Component.literal("§c此命令需要指定目标玩家"));
                                return 0;
                            }
                            ActionEngine.triggerManually(id, self);
                            ctx.getSource().sendSystemMessage(Component.literal("§a触发动作: " + id));
                            return 1;
                        }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> setEnabledCommand(String name, boolean enabled) {
        return Commands.literal(name)
                .then(Commands.argument("id", StringArgumentType.string())
                        .suggests((ctx, builder) -> {
                            ActionConfig cfg = ActionEngine.getConfig();
                            if (cfg != null) {
                                return SharedSuggestionProvider.suggest(
                                        cfg.actions.stream().map(a -> a.id).collect(Collectors.toList()),
                                        builder);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> {
                            String id = StringArgumentType.getString(ctx, "id");
                            ActionConfig cfg = ActionEngine.getConfig();
                            if (cfg != null && cfg.setEnabled(id, enabled)) {
                                ctx.getSource().sendSystemMessage(Component.literal((enabled ? "§a已启用动作: " : "§a已禁用动作: ") + id));
                            } else {
                                ctx.getSource().sendSystemMessage(Component.literal("§c动作不存在: " + id));
                            }
                            return 1;
                        }));
    }
}
