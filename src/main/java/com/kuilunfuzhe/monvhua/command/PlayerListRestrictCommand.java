package com.kuilunfuzhe.monvhua.command;

import com.kuilunfuzhe.monvhua.network.playerlist.PlayerListRestrictS2CPacket;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * 玩家列表限制命令（全局开关）。
 * 用法：/restrict playerlist true/false
 * 启用后，服务器所有生存/冒险模式的玩家将无法通过Tab键打开玩家列表。
 */
public final class PlayerListRestrictCommand {

    private PlayerListRestrictCommand() {
    }

    /**
     * 注册命令到 Brigadier 分发器。
     */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
                                net.minecraft.core.HolderLookup.Provider registryAccess,
                                Commands.CommandSelection environment) {
        dispatcher.register(restrictRoot("restrict_限制"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> restrictRoot(String name) {
        return Commands.literal(name)
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("playerlist_玩家列表")
                        .then(Commands.argument("value", BoolArgumentType.bool())
                                .executes(PlayerListRestrictCommand::execute)));
    }

    /**
     * 执行全局玩家列表限制开关，广播给所有在线玩家并持久化状态。
     */
    private static int execute(CommandContext<CommandSourceStack> context) {
        boolean value = BoolArgumentType.getBool(context, "value");

        // 更新配置并持久化到磁盘
        PlayerListRestrictConfig.getInstance().setEnabled(value);

        // 广播给所有在线玩家
        PlayerListRestrictS2CPacket packet = new PlayerListRestrictS2CPacket(value);
        for (ServerPlayer player : context.getSource().getServer().getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, packet);
        }

        String status = value ? "§c已启用" : "§a已禁用";
        context.getSource().sendSuccess(
                () -> Component.literal(status + " 玩家列表限制（全局）"),
                true
        );
        return 1;
    }

    /**
     * 查询当前全局玩家列表限制是否启用。
     */
    public static boolean isRestricted() {
        return PlayerListRestrictConfig.getInstance().isEnabled();
    }
}
