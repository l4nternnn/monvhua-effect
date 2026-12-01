package com.kuilunfuzhe.monvhua.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes;
import com.kuilunfuzhe.monvhua.features.evil_eyes.server.CameraWatchManager;
import com.kuilunfuzhe.monvhua.util.RaycastHelper;
import java.util.Collection;
import java.util.List;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * /watch 命令，用于观看准星指向的实体或按名称查找实体进行观看。
 * 支持射线检测自动查找实体、按名称匹配实体，以及设置相机偏移角度和距离。
 */
public class WatchCommand {
    /**
     * 注册 /watch 命令及其子命令（angle 等）。
     */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
                                CommandBuildContext registryAccess,
                                Commands.CommandSelection environment) {
        dispatcher.register(watchRoot("watch_观看"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> watchRoot(String name) {
        return Commands.literal(name)
                .then(Commands.argument("target", StringArgumentType.string())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(getAllEntityNames(context.getSource()), builder))
                        .executes(WatchCommand::executeWatchByName))
                .executes(WatchCommand::executeWatchLooking)
                .then(angleCommand("angle_角度"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> angleCommand(String name) {
        return Commands.literal(name)
                .then(Commands.argument("yaw", FloatArgumentType.floatArg())
                        .then(Commands.argument("pitch", FloatArgumentType.floatArg())
                                .then(Commands.argument("distance", DoubleArgumentType.doubleArg(0.5, 10.0))
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayer();
                                            float yaw = FloatArgumentType.getFloat(ctx, "yaw");
                                            float pitch = FloatArgumentType.getFloat(ctx, "pitch");
                                            double distance = DoubleArgumentType.getDouble(ctx, "distance");
                                            CameraWatchManager.setOffset(player, yaw, pitch, distance);
                                            player.displayClientMessage(Component.literal(String.format("§a相机偏移已设置: yaw=%.1f° pitch=%.1f° distance=%.1f", yaw, pitch, distance)), false);
                                            return 1;
                                        }))
                                .then(resetAngleCommand("reset_重置"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> resetAngleCommand(String name) {
        return Commands.literal(name)
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayer();
                    CameraWatchManager.resetOffset(player);
                    player.displayClientMessage(Component.literal("§a相机偏移已重置为默认值"), false);
                    return 1;
                });
    }

    /**
     * 无参数执行：观看准星指向的实体。
     * 如果当前正在观看则停止，否则通过射线检测获取目标实体并开始观看。
     */
    private static int executeWatchLooking(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer viewer = ctx.getSource().getPlayer();
        if (viewer == null) return 0;

        // 如果正在观看，则停止
        if (CameraWatchManager.isWatching(viewer)) {
            CameraWatchManager.stopWatching(viewer, viewer.getServer());
            viewer.displayClientMessage(Component.literal("§a已停止观看"), false);
            return 1;
        }

        // 检查配置限制
        if (Evil_Eyes.configManager == null) {
            viewer.displayClientMessage(Component.literal("§c配置未初始化"), false);
            return 0;
        }

        // 否则尝试观看准星指向的实体
        Entity target = RaycastHelper.getTargetEntity(viewer, 50.0);
        if (target == null) {
            viewer.displayClientMessage(Component.literal("§c未对准任何实体"), false);
            return 0;
        }
        int watchStage = Evil_Eyes.getPlayerStage(viewer, Evil_Eyes.configManager);
        Evil_Eyes.startWatchSession(viewer, target.getUUID(), viewer.level().getGameTime());
        viewer.displayClientMessage(Component.literal("§a开始观看 " + target.getName().getString() + " (阶段" + watchStage + ")"), false);
        return 1;
    }

    /**
     * 按名称观看目标（玩家名或实体自定义名，不区分大小写）。
     */
    private static int executeWatchByName(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer viewer = ctx.getSource().getPlayer();
        if (viewer == null) return 0;

        String name = StringArgumentType.getString(ctx, "target");
        Entity target = findEntityByName(viewer, name);
        if (target == null) {
            viewer.displayClientMessage(Component.literal("§c未找到名为 " + name + " 的实体"), false);
            return 0;
        }

        // 如果已经在观看，先停止
        if (CameraWatchManager.isWatching(viewer)) {
            CameraWatchManager.stopWatching(viewer, viewer.getServer());
        }

        // 检查配置限制
        if (Evil_Eyes.configManager == null) {
            viewer.displayClientMessage(Component.literal("§c配置未初始化"), false);
            return 0;
        }

        int stage = Evil_Eyes.getPlayerStage(viewer, Evil_Eyes.configManager);
        Evil_Eyes.startWatchSession(viewer, target.getUUID(), viewer.level().getGameTime());
        viewer.displayClientMessage(Component.literal("§a开始观看 " + target.getName().getString() + " (阶段" + stage + ")"), false);
        return 1;
    }

    /**
     * 服务端射线检测获取玩家准星对准的实体。
     * @param maxDistance 最大检测距离
     * @return 命中的实体，未命中则返回 null
     */
    private static Entity getTargetEntity(ServerPlayer player, double maxDistance) {
        Vec3 start = player.getEyePosition();
        Vec3 direction = player.getViewVector(1.0f);
        Vec3 end = start.add(direction.scale(maxDistance));

        // 先检测实体
        EntityHitResult entityHit = raycastEntity(player, start, end, maxDistance);
        if (entityHit != null) return entityHit.getEntity();

        return null;
    }

    /**
     * 射线碰撞检测：遍历所有实体，找到视线路径上最近的命中实体。
     * 遍历附近实体的性能可接受，因为命令调用频率低。
     * @param maxDistance 最大检测距离（平方距离用于粗略过滤）
     * @return 最近的实体命中结果，未命中则返回 null
     */
    private static EntityHitResult raycastEntity(ServerPlayer player, Vec3 start, Vec3 end, double maxDistance) {
        // 简单遍历附近实体（性能可接受，因为调用频率低）
        double closest = maxDistance;
        EntityHitResult closestHit = null;
        for (Entity entity : player.level().getAllEntities()) {
            if (entity == player) continue;
            if (!entity.isAlive()) continue;
            // 粗略距离过滤
            double distToStart = entity.distanceToSqr(start);
            if (distToStart > maxDistance * maxDistance) continue;
            // 更精确的射线相交检测（使用实体的边界框）
            var hit = entity.getBoundingBox().clip(start, end);
            if (hit.isPresent()) {
                double dist = start.distanceTo(hit.get());
                if (dist < closest) {
                    closest = dist;
                    closestHit = new EntityHitResult(entity, hit.get());
                }
            }
        }
        return closestHit;
    }

    /**
     * 按名称查找实体：先匹配自定义名称，再匹配玩家名（均不区分大小写）。
     * @param name 目标名称
     * @return 匹配的实体，未找到则返回 null
     */
    private static Entity findEntityByName(ServerPlayer player, String name) {
        for (Entity e : player.level().getAllEntities()) {
            if (e.hasCustomName() && e.getCustomName().getString().equalsIgnoreCase(name)) {
                return e;
            }
            if (e instanceof Player && e.getName().getString().equalsIgnoreCase(name)) {
                return e;
            }
        }
        return null;
    }

    private static Collection<String> getAllEntityNames(CommandSourceStack source) {
        // 简化实现，返回空集合，不影响使用（建议功能可后续完善）
        return List.of();
    }
}
