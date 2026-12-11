package com.kuilunfuzhe.monvhua.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes;
import com.kuilunfuzhe.monvhua.features.evil_eyes.WallEyeSurface;
import com.kuilunfuzhe.monvhua.features.evil_eyes.server.CameraWatchManager;
import com.kuilunfuzhe.monvhua.features.evil_eyes.server.WallEyeManager;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.ViewLogicS2C;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.ViewModeS2C;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import java.util.Map;
import java.util.UUID;

/**
 * /clairvoyance 命令，管理千里眼锚点和观看模式切换。
 * 支持清除锚点（自身/指定玩家/全部）和切换观看模式（旧版客户端盔甲架 / 新版服务端相机）。
 */
public class ClairvoyanceCommand {
    /**
     * 注册 /clairvoyance 命令及其子命令。
     * @param dispatcher 命令分发器
     * @param registryAccess 注册表访问器
     * @param environment 注册环境
     */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext registryAccess, Commands.CommandSelection environment) {
        dispatcher.register(clairvoyanceRoot("clairvoyance_千里眼"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> clairvoyanceRoot(String name) {
        return Commands.literal(name)
                .then(clearAnchorsCommand("clearanchors_清除锚点"))
                .then(viewModeCommand("viewmode_观看模式"))
                .then(viewLogicCommand("viewlogic_显示逻辑"))
                .then(Commands.literal("parasite_寄生眼")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(ClairvoyanceCommand::watchParasite)));
    }

    private static int watchParasite(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer viewer = ctx.getSource().getPlayerOrException();
        ServerPlayer host = ctx.getSource().getServer().getPlayerList()
                .getPlayerByName(StringArgumentType.getString(ctx, "player"));
        if (host == null || !CameraWatchManager.startWatchingParasite(viewer, host)) {
            ctx.getSource().sendFailure(Component.translatable("message.monvhua.wall_eye.resonance_unavailable"));
            return 0;
        }
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> clearAnchorsCommand(String name) {
        return Commands.literal(name)
                .executes(ClairvoyanceCommand::clearOwnAnchors)
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(source -> source.hasPermission(2))
                        .executes(ctx -> clearOtherAnchors(ctx, StringArgumentType.getString(ctx, "player"))))
                .then(Commands.literal("all_全部")
                        .requires(source -> source.hasPermission(2))
                        .executes(ctx -> clearAllAnchors(ctx.getSource())));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> viewModeCommand(String name) {
        return Commands.literal(name)
                .then(Commands.literal("legacy_旧版")
                        .executes(ctx -> setViewMode(ctx, "legacy")))
                .then(Commands.literal("modern_新版")
                        .executes(ctx -> setViewMode(ctx, "modern")))
                .then(Commands.literal("viewport_预览")
                        .executes(ctx -> setViewMode(ctx, "viewport")))
                .then(Commands.literal("wall_eye_墙眼")
                        .executes(ctx -> setViewMode(ctx, WallEyeSurface.VIEW_MODE)))
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    String current = MonvhuaMod.getClairvoyanceViewMode(player.getUUID());
                    String modeName = getViewModeDisplayName(current);
                    player.displayClientMessage(Component.literal("§6当前观看模式: " + modeName), false);
                    player.displayClientMessage(Component.literal("§7使用 /clairvoyance_千里眼 viewmode_观看模式 <legacy_旧版|modern_新版|viewport_预览|wall_eye_墙眼> 切换"), false);
                    return 1;
                });
    }

    /**
     * 切换观看模式并停止当前正在进行的观看。
     * @param ctx 命令上下文
     * @param mode 模式标识："legacy" 或 "modern"
     */
    private static int setViewMode(CommandContext<CommandSourceStack> ctx, String mode) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String previous = MonvhuaMod.getClairvoyanceViewMode(player.getUUID());
        MonvhuaMod.VIEW_MODE_PREFERENCE.put(player.getUUID(), mode);
        if (WallEyeSurface.VIEW_MODE.equals(previous) && !WallEyeSurface.VIEW_MODE.equals(mode)) {
            WallEyeManager.leaveMode(player);
        }
        ServerPlayNetworking.send(player, new ViewModeS2C(mode));

        // 如果在观看中，停止当前观看
        if (!WallEyeManager.busy(player) && CameraWatchManager.isWatching(player)) {
            CameraWatchManager.stopWatching(player, player.getServer());
        }
        if (Evil_Eyes.isWatching(player)) {
            Evil_Eyes.forceStopWatching(player, player.getServer());
        }

        String displayName = getViewModeDisplayName(mode);
        player.displayClientMessage(Component.literal("§a已切换到观看模式: " + displayName), false);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> viewLogicCommand(String name) {
        return Commands.literal(name)
                .then(Commands.literal("six_六视角")
                        .executes(ctx -> setViewLogic(ctx, "six")))
                .then(Commands.literal("single_单视角")
                        .executes(ctx -> setViewLogic(ctx, "single")))
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    String current = MonvhuaMod.VIEW_LOGIC_PREFERENCE.getOrDefault(player.getUUID(), "six");
                    player.displayClientMessage(Component.literal("§6当前显示逻辑: " + getViewLogicDisplayName(current)), false);
                    player.displayClientMessage(Component.literal("§7使用 /clairvoyance_千里眼 viewlogic_显示逻辑 <six_六视角|single_单视角> 切换"), false);
                    return 1;
                });
    }

    private static int setViewLogic(CommandContext<CommandSourceStack> ctx, String mode) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String normalized = "single".equals(mode) ? "single" : "six";
        MonvhuaMod.VIEW_LOGIC_PREFERENCE.put(player.getUUID(), normalized);
        ServerPlayNetworking.send(player, new ViewLogicS2C(normalized));
        player.displayClientMessage(Component.literal("§a已切换到显示逻辑: " + getViewLogicDisplayName(normalized)), false);
        return 1;
    }

    private static String getViewLogicDisplayName(String mode) {
        return "single".equals(mode) ? "§e单视角" : "§b六视角";
    }

    private static String getViewModeDisplayName(String mode) {
        return switch (mode) {
            case WallEyeSurface.VIEW_MODE -> "§b墙眼";
            case "legacy" -> "§e旧版(客户端盔甲架)";
            case "viewport" -> "§bViewport(界面预览)";
            default -> "§a新版(服务端CameraWatch)";
        };
    }

    /**
     * 清除当前玩家自己的所有千里眼锚点。
     */
    private static int clearOwnAnchors(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayerOrException();
        MinecraftServer server = source.getServer();
        int count = Evil_Eyes.clearAnchorsForPlayer(player.getUUID(), server);
        source.sendSuccess(() -> Component.literal("已清除 " + count + " 个锚点").withStyle(ChatFormatting.GREEN), false);
        return count;
    }

    /**
     * 清除指定名称玩家的所有千里眼锚点（需要 OP 权限）。
     * @param playerName 目标玩家名
     */
    private static int clearOtherAnchors(CommandContext<CommandSourceStack> ctx, String playerName) {
        CommandSourceStack source = ctx.getSource();
        MinecraftServer server = source.getServer();
        ServerPlayer target = server.getPlayerList().getPlayerByName(playerName);
        if (target == null) {
            source.sendFailure(Component.literal("玩家 " + playerName + " 不在线"));
            return 0;
        }
        int count = Evil_Eyes.clearAnchorsForPlayer(target.getUUID(), server);
        source.sendSuccess(() -> Component.literal("已清除 " + playerName + " 的 " + count + " 个锚点").withStyle(ChatFormatting.GREEN), false);
        return count;
    }

    /**
     * 清除所有玩家的所有千里眼锚点（需要 OP 权限）。
     * 通过 armorStandOwner 映射遍历所有盔甲架，移除映射并产生爆炸效果。
     */
    private static int clearAllAnchors(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        Level world = server.getLevel(Level.OVERWORLD);
        if (world == null) return 0;
        int count = 0;
        // 遍历盔甲架映射的副本，避免并发修改
        for (Map.Entry<UUID, UUID> entry : Evil_Eyes.armorStandOwner.entrySet().stream().toList()) {
            UUID standId = entry.getKey();
            Entity stand = world.getEntity(standId);
            if (stand instanceof ArmorStand armorStand) {
                // 移除映射
                Evil_Eyes.armorStandOwner.remove(standId);
                Evil_Eyes.armorStandSpawnTick.remove(standId);
                UUID ownerId = entry.getValue();
                if (ownerId != null) {
                    Evil_Eyes.configManager.removeActiveParrot(ownerId);
                }
                // 产生爆炸效果
                Evil_Eyes.sendExplosionToNearbyPlayers(armorStand, server);
                armorStand.remove(Entity.RemovalReason.DISCARDED);
                count++;
            }
        }
        int finalCount = count;
        source.sendSuccess(() -> Component.literal("已清除所有 " + finalCount + " 个锚点").withStyle(ChatFormatting.GREEN), false);
        return count;
    }
}
