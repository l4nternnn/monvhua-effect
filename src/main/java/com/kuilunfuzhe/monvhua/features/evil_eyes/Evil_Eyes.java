package com.kuilunfuzhe.monvhua.features.evil_eyes;

import com.kuilunfuzhe.monvhua.config.GlobalConfigManager;
import com.kuilunfuzhe.monvhua.event.tag_pitch;
import com.kuilunfuzhe.monvhua.features.evil_eyes.server.CameraWatchManager;
import com.kuilunfuzhe.monvhua.features.evil_eyes.server.WallEyeManager;
import com.kuilunfuzhe.monvhua.item.evil_eyes.ClairvoyanceItem;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.*;
import com.kuilunfuzhe.monvhua.network.general_stage.GeneralStagePackets.*;
//import com.shushuwonie.client.network.clairvoyance.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.Rotations;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 千里眼核心功能模块 —— 玩家标记/盔甲架锚点/观看会话/网络包处理/锚点爆炸粒子
 * <p>
 * 负责处理千里眼(Clairvoyance)物品的所有服务端逻辑：
 * <ul>
 *   <li>实体标记：手动标记、自动标记（实体注视检测）、过期/超出范围清理</li>
 *   <li>盔甲架锚点：放置、存活时间扫描、视线方向检测标记、超时爆炸销毁</li>
 *   <li>观看会话：启动、每日次数消耗判定、超时强制退出</li>
 *   <li>全局配置：接收客户端配置请求、OP玩家配置更新与广播</li>
 * </ul>
 */
public class Evil_Eyes {
    /** 每个玩家的绝对标记上限 */
    public static final int MAX_MARKED_ENTITIES = 5;
    public static final String SIGNED_EVIL_KEY = "signed_evil";
    public static final String SIGNED_EVIL_ID_KEY = "signed_evil_id";
    public static Item CLAIRVOYANCE_ITEM;

    private static final double ANCHOR_RANGE = 30.0;
    private static final double ANCHOR_RANGE_SQ = ANCHOR_RANGE * ANCHOR_RANGE;
    private static final int TICKS_PER_SECOND = 20;
    private static final int ANCHOR_TIMEOUT_TICKS = 3600;      // 180 秒
    private static final int INITIAL_MARK_TICKS = 40;           // 2 秒
    private static final int COOLDOWN_TICKS = 20 * TICKS_PER_SECOND;
    private static final double PARTICLE_BROADCAST_RANGE_SQ = 64.0 * 64.0;
    private static final int GAZE_ALERT_TYPE_PLAYER = 0;
    private static final int GAZE_ALERT_TYPE_ANCHOR = 1;
    private static final int GAZE_ALERT_DURATION_TICKS = 30;
    private static final int GAZE_ALERT_SYNC_INTERVAL_TICKS = 10;

    /** 玩家标记列表：玩家UUID → (目标UUID → 过期tick) */
    private static final Map<UUID, Map<UUID, Long>> playerMarkedEntities = new ConcurrentHashMap<>();
    /**
     * 手动取消标记冷却表：被取消的实体在冷却期内不会被锚点/自动标记重新加回。
     * key=实体UUID, value=冷却结束tick（当前tick+100，即5秒）
     */
    private static final Map<UUID, Map<UUID, Long>> recentlyUnmarked = new ConcurrentHashMap<>();
    /**
     * 超出范围追踪表：当标记实体离开标记玩家的30格范围时记录首次检测tick，
     * 持续超出20tick（1秒）后自动移除标记。key=玩家UUID → (实体UUID → 首次超出tick)
     */
    private static final Map<UUID, Map<UUID, Long>> outOfRangeSince = new ConcurrentHashMap<>();
    private static final Map<String, Long> gazeAlertLastSync = new ConcurrentHashMap<>();
    private static final Logger LOGGER = LoggerFactory.getLogger("Clairvoyance");



    /**
     * 观看会话内部数据记录
     * <ul>
     *   <li>{@code targetUuid} —— 被观看实体的UUID</li>
     *   <li>{@code startTick} —— 会话开始的游戏刻</li>
     *   <li>{@code counted} —— 是否已扣除每日次数（防止同一会话重复扣减）</li>
     * </ul>
     */
    private static class WatchingInfo {
        UUID targetUuid;
        long startTick;
        boolean counted;
        WatchingInfo(UUID targetUuid, long startTick) {
            this.targetUuid = targetUuid;
            this.startTick = startTick;
            this.counted = false;
        }
    }
    /** 活跃观看会话：观看者UUID → WatchingInfo */
    private static final Map<UUID, WatchingInfo> watchingPlayers = new ConcurrentHashMap<>();

    /** 盔甲架锚点归属：盔甲架UUID → 主人UUID */
    public static final Map<UUID, UUID> armorStandOwner = new ConcurrentHashMap<>();
    /** 盔甲架锚点生成时刻：盔甲架UUID → 生成时的游戏刻（用于180秒超时判定） */
    public static final Map<UUID, Long> armorStandSpawnTick = new ConcurrentHashMap<>();

    /** 粒子效果发送计数器，每tick自增，每10tick（0.5秒）触发一次锚点粒子广播 */
    private static int particleTickCounter = 0;

    /** 全局配置管理器引用，由 {@link #initialize} 设置 */
    public static GlobalConfigManager configManager;

//    static {
//        Identifier id = Identifier.of("monvhua", "clairvoyance_item");
//        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id);
//        Item.Settings settings = new Item.Settings()
//                .registryKey(key)
//                .translationKey("item.clairvoyance.clairvoyance_item")
//                .maxCount(1);
//        CLAIRVOYANCE_ITEM = new ClairvoyanceItem(settings);
//    }
//
//    static {
//        CLAIRVOYANCE_ITEM = new ClairvoyanceItem(new Item.Settings().maxCount(1));
//    }


    // ========== 辅助方法 ==========
    /** 清空信号UUID：发送全零UUID到客户端表示"清除标记列表"，作为批量更新的前置操作 */
    private static final UUID CLEAR_SIGNAL = new UUID(0, 0);

    private static void sendMarkedListToClient(ServerPlayer player, Map<UUID, Long> marks, int maxDisplayCount) {
        ServerPlayNetworking.send(player, new EntityMarkedS2C(CLEAR_SIGNAL, ""));
        for (Map.Entry<UUID, Long> entry : marks.entrySet()) {
            UUID uuid = entry.getKey();
            Entity e = player.level().getEntity(uuid);
            // 过滤锚点盔甲架
            if (!canMarkTarget(e)) {
                marks.remove(uuid);
                continue;
            }
            String name = e == null ? "未知实体" : e.getName().getString();
            ServerPlayNetworking.send(player, new EntityMarkedS2C(uuid, name, tag_pitch.tagForEntity(e)));
        }
    }

    private static int getCurrentMarkCount(UUID playerUuid) {
        Map<UUID, Long> marks = playerMarkedEntities.get(playerUuid);
        int markCount = marks == null ? 0 : marks.size();
        int activeAnchors = configManager != null ? configManager.getActiveParrotCount(playerUuid) : 0;
        return markCount + activeAnchors;
    }

    private static boolean isAnchorStand(Entity e) {
        if (!(e instanceof ArmorStand as)) return false;
        Component name = as.getCustomName();
        return name != null && "clairvoyance_evil_eyes".equals(name.getString());
    }

    public static boolean hasClairvoyanceItem(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).getItem() == CLAIRVOYANCE_ITEM) {
                return true;
            }
        }
        return false;
    }

    public static int getRawMonvhuaScore(ServerPlayer player) {
        Objective objective = player.getScoreboard().getObjective("monvhua");
        if (objective == null) return 0;
        var score = player.getScoreboard().getPlayerScoreInfo(player, objective);
        return score == null ? 0 : score.value();
    }

    private static void syncGazeAlert(ServerPlayer player, Entity watcher, int type, long now) {
        if (player == null || watcher == null) {
            return;
        }
        String key = player.getUUID() + ":" + type + ":" + watcher.getUUID();
        Long lastSync = gazeAlertLastSync.get(key);
        if (lastSync != null && now - lastSync < GAZE_ALERT_SYNC_INTERVAL_TICKS) {
            return;
        }
        gazeAlertLastSync.put(key, now);
        ServerPlayNetworking.send(player, new ClairvoyanceGazeAlertS2C(type, tag_pitch.entityDisplayName(watcher), 1, GAZE_ALERT_DURATION_TICKS));
    }

    public static boolean canMarkTarget(Entity entity) {
        return entity instanceof LivingEntity
                && entity.isAlive()
                && !isAnchorStand(entity)
                && !isTaggedPlayer(entity);
    }

    private static boolean isTaggedPlayer(Entity entity) {
        return entity instanceof ServerPlayer
                && entity.getTags().contains("eye_ignore");
    }

    /**
     * 根据玩家的记分板分数计算当前千里眼阶段
     *
     * @param player 目标玩家
     * @param mgr    全局配置管理器，用于将原始分数映射为阶段值
     * @return 阶段编号（1~N），记分板不存在或无分数时返回1
     */
    public static int getPlayerStage(ServerPlayer player, GlobalConfigManager mgr) {
        Scoreboard scoreboard = player.getScoreboard();
        Objective objective = scoreboard.getObjective("monvhua");
        if (objective == null) return 1;
        var score = scoreboard.getPlayerScoreInfo(player, objective);
        if (score == null) return 1;
        int rawScore = Math.clamp(score.value(), 0, 100);
        return mgr.getStageByScore(rawScore);
    }

    private static int configuredMarkExpireTicks(int stage) {
        int seconds = configManager != null ? configManager.getStageConfig(stage).markExpireSeconds() : 20;
        return Math.max(1, seconds) * TICKS_PER_SECOND;
    }

    public static UUID ensureSignedItemId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return CLEAR_SIGNAL;
        }
        CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag nbt = existing != null ? existing.copyTag() : new CompoundTag();
        UUID itemId = parseUuid(nbt.getString(SIGNED_EVIL_ID_KEY).orElse(null));
        if (itemId == null) {
            itemId = UUID.randomUUID();
            nbt.putString(SIGNED_EVIL_ID_KEY, itemId.toString());
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
        }
        return itemId;
    }

    private static UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static UUID signedItemOwner(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return null;
        }
        CompoundTag nbt = customData.copyTag();
        return parseUuid(nbt.getString(SIGNED_EVIL_KEY).orElse(null));
    }

    private static boolean isSignedItemOwnedBy(ItemStack stack, UUID ownerUuid) {
        UUID signedOwner = signedItemOwner(stack);
        return signedOwner != null && signedOwner.equals(ownerUuid);
    }

    private static boolean clearSignedItemMark(ItemStack stack, UUID ownerUuid, UUID itemId) {
        if (!isSignedItemOwnedBy(stack, ownerUuid)) {
            return false;
        }
        UUID currentId = ensureSignedItemId(stack);
        if (!currentId.equals(itemId)) {
            return false;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return false;
        }
        CompoundTag nbt = customData.copyTag();
        nbt.remove(SIGNED_EVIL_KEY);
        nbt.remove(SIGNED_EVIL_ID_KEY);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
        return true;
    }

    private static String signedItemLabel(ItemStack stack, ServerPlayer holder) {
        String itemName = stack.getHoverName().getString();
        String holderName = holder == null ? "Unknown" : holder.getName().getString();
        return itemName + " @ " + holderName;
    }

    public static void syncSignedItemListToClient(ServerPlayer player) {
        ServerPlayNetworking.send(player, new SignedItemListS2C(true, CLEAR_SIGNAL, ""));
        UUID ownerUuid = player.getUUID();
        for (ServerPlayer holder : player.getServer().getPlayerList().getPlayers()) {
            for (int i = 0; i < holder.getInventory().getContainerSize(); i++) {
                ItemStack stack = holder.getInventory().getItem(i);
                if (!isSignedItemOwnedBy(stack, ownerUuid)) {
                    continue;
                }
                UUID itemId = ensureSignedItemId(stack);
                ServerPlayNetworking.send(player, new SignedItemListS2C(false, itemId, signedItemLabel(stack, holder)));
            }
        }
        for (ServerLevel world : player.getServer().getAllLevels()) {
            for (Entity entity : world.getAllEntities()) {
                if (!(entity instanceof ItemEntity itemEntity)) {
                    continue;
                }
                ItemStack stack = itemEntity.getItem();
                if (!isSignedItemOwnedBy(stack, ownerUuid)) {
                    continue;
                }
                UUID itemId = ensureSignedItemId(stack);
                ServerPlayNetworking.send(player, new SignedItemListS2C(false, itemId, signedItemLabel(stack, null)));
            }
        }
    }

    public static boolean deleteSignedItemMark(ServerPlayer player, UUID itemId) {
        UUID ownerUuid = player.getUUID();
        boolean removed = false;
        for (ServerPlayer holder : player.getServer().getPlayerList().getPlayers()) {
            for (int i = 0; i < holder.getInventory().getContainerSize(); i++) {
                ItemStack stack = holder.getInventory().getItem(i);
                if (clearSignedItemMark(stack, ownerUuid, itemId)) {
                    holder.getInventory().setChanged();
                    removed = true;
                }
            }
        }
        for (ServerLevel world : player.getServer().getAllLevels()) {
            for (Entity entity : world.getAllEntities()) {
                if (!(entity instanceof ItemEntity itemEntity)) {
                    continue;
                }
                if (clearSignedItemMark(itemEntity.getItem(), ownerUuid, itemId)) {
                    removed = true;
                }
            }
        }
        syncSignedItemListToClient(player);
        return removed;
    }

    private static void addUnmarkCooldown(UUID playerUuid, UUID targetUuid, long expireTick) {
        recentlyUnmarked.computeIfAbsent(playerUuid, ignored -> new ConcurrentHashMap<>()).put(targetUuid, expireTick);
    }

    private static boolean isUnmarkCoolingDown(UUID playerUuid, UUID targetUuid, long now) {
        Map<UUID, Long> cooldowns = recentlyUnmarked.get(playerUuid);
        return cooldowns != null && cooldowns.getOrDefault(targetUuid, 0L) > now;
    }

    public static boolean isUnmarkCoolingDownFor(UUID playerUuid, UUID targetUuid, long now) {
        return isUnmarkCoolingDown(playerUuid, targetUuid, now);
    }

    private static void clearUnmarkCooldown(UUID playerUuid, UUID targetUuid) {
        Map<UUID, Long> cooldowns = recentlyUnmarked.get(playerUuid);
        if (cooldowns == null) {
            return;
        }
        cooldowns.remove(targetUuid);
        if (cooldowns.isEmpty()) {
            recentlyUnmarked.remove(playerUuid);
        }
    }

    private static void pruneUnmarkCooldowns(long now) {
        for (Map.Entry<UUID, Map<UUID, Long>> entry : recentlyUnmarked.entrySet().stream().toList()) {
            entry.getValue().entrySet().removeIf(cooldown -> cooldown.getValue() <= now);
            if (entry.getValue().isEmpty()) {
                recentlyUnmarked.remove(entry.getKey());
            }
        }
    }

    public static void syncUnmarkCooldownListToClient(ServerPlayer player) {
        ServerPlayNetworking.send(player, new UnmarkCooldownS2C(true, CLEAR_SIGNAL, "", 0));
        Map<UUID, Long> cooldowns = recentlyUnmarked.get(player.getUUID());
        if (cooldowns == null) {
            return;
        }
        long now = player.level().getGameTime();
        for (Map.Entry<UUID, Long> entry : cooldowns.entrySet()) {
            int remainingTicks = (int) Math.max(0L, entry.getValue() - now);
            if (remainingTicks <= 0) {
                continue;
            }
            Entity entity = player.level().getEntity(entry.getKey());
            String name = entity == null ? entry.getKey().toString().substring(0, 8) : tag_pitch.entityDisplayName(entity);
            ServerPlayNetworking.send(player, new UnmarkCooldownS2C(false, entry.getKey(), name, remainingTicks));
        }
    }

    // 保留视线检测方法（虽然后面不用，但其他功能可能调用）
    private static boolean hasLineOfSight(Entity entity, Entity target) {
        Level world = entity.level();
        Vec3 start = entity.getEyePosition();
        Vec3 end = target.getEyePosition();
        ClipContext context = new ClipContext(start, end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                entity);
        HitResult result = world.clip(context);
        return result.getType() == HitResult.Type.MISS ||
                (result.getType() == HitResult.Type.ENTITY && ((EntityHitResult) result).getEntity() == target);
    }

    /**
     * 向锚点附近的玩家发送爆炸粒子包（锚点被摧毁时的视觉反馈）
     *
     * @param stand  被销毁的盔甲架锚点
     * @param server 服务端实例
     */
    public static void sendExplosionToNearbyPlayers(Entity stand, MinecraftServer server) {
        if (stand == null) return;
        Vec3 pos = stand.position();
        // 向半径64格（64^2=4096）内的所有玩家发送爆炸包
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.distanceToSqr(pos) < PARTICLE_BROADCAST_RANGE_SQ) {
                ServerPlayNetworking.send(player, new ExplosionParticleS2C(pos));
            }
        }
    }

    /** 玩家锚点位置信息：玩家UUID → 锚点位置与最后观测时间 */
    public static final Map<UUID, AnchorInfo> anchors = new ConcurrentHashMap<>();

    /** 锚点位置信息记录（用于玩家放置的盔甲架锚点追踪） */
    public static class AnchorInfo {
        /** 锚点世界坐标 */
        public Vec3 pos;
        /** 最后一次被扫描到的时间戳 */
        public long lastSeenTime;
    }

    /**
     * 判断玩家是否处于观看模式（通过 watchingPlayers 表判定）
     *
     * @param player 目标玩家
     * @return 是否正在观看某个实体
     */
    public static boolean isWatching(ServerPlayer player) {
        return watchingPlayers.containsKey(player.getUUID());
    }

    /**
     * 强制退出观看模式 —— 移除会话记录并发送退出包。
     * 用于超时、受伤、断线等场景的强制退出。
     *
     * @param player 目标玩家
     * @param server 服务端实例
     */
    public static void forceStopWatching(ServerPlayer player, MinecraftServer server) {
        if (WallEyeManager.stopWatch(player)) return;
        watchingPlayers.remove(player.getUUID());
        CameraWatchManager.stopWatching(player, server);
        ServerPlayNetworking.send(player, new ForceExitViewS2C());
    }

    /**
     * 启动一个带超时追踪的观看会话（供 /watch 命令等调用）
     * 添加到 watchingPlayers 使得 tick 处理器能进行超时强制退出和次数消耗
     */
    public static void startWatchSession(ServerPlayer player, UUID targetUuid, long currentTick) {
        watchingPlayers.remove(player.getUUID());
        watchingPlayers.put(player.getUUID(), new WatchingInfo(targetUuid, currentTick));
        CameraWatchManager.startWatching(player, targetUuid, player.getServer());
    }

    /**
     * 清除指定玩家的标记列表（用于断线清理）
     */
    public static void clearPlayerMarks(UUID playerUuid) {
        playerMarkedEntities.remove(playerUuid);
    }

    /**
     * 程序化添加标记（供 signed_evil 等功能使用）
     */
    public static void addMark(UUID markerUuid, UUID targetUuid, long expiryTick) {
        playerMarkedEntities.computeIfAbsent(markerUuid, k -> new ConcurrentHashMap<>())
            .put(targetUuid, expiryTick);
    }

    public static boolean addMark(ServerPlayer marker, Entity target, long expiryTick) {
        if (marker == null || !canMarkTarget(target)) {
            return false;
        }
        addMark(marker.getUUID(), target.getUUID(), expiryTick);
        return true;
    }

    /**
     * 检查标记是否活跃
     */
    public static boolean hasActiveMark(UUID markerUuid, UUID targetUuid) {
        Map<UUID, Long> marks = playerMarkedEntities.get(markerUuid);
        return marks != null && marks.containsKey(targetUuid);
    }


    /**
     * 同步标记列表到客户端（供 signed_evil 等功能使用）
     */
    public static void syncMarkedListToClient(ServerPlayer marker) {
        Map<UUID, Long> marks = playerMarkedEntities.get(marker.getUUID());
        if (marks == null) {
            ServerPlayNetworking.send(marker, new EntityMarkedS2C(CLEAR_SIGNAL, ""));
            return;
        }
        int stage = getPlayerStage(marker, configManager);
        int maxMarks = configManager.getStageConfig(stage).maxMarks();
        sendMarkedListToClient(marker, marks, maxMarks);
    }

    public static void syncAnchorListToClient(ServerPlayer player) {
        ServerPlayNetworking.send(player, new AnchorListS2C(true, CLEAR_SIGNAL, Vec3.ZERO, ""));
        int index = 1;
        for (Map.Entry<UUID, UUID> entry : armorStandOwner.entrySet().stream().toList()) {
            if (!entry.getValue().equals(player.getUUID())) {
                continue;
            }
            Entity stand = player.level().getEntity(entry.getKey());
            if (!(stand instanceof ArmorStand) || !stand.isAlive()) {
                continue;
            }
            Vec3 pos = stand.position();
            String label = String.format(Locale.ROOT, "Anchor %d (%.0f, %.0f, %.0f)", index++, pos.x, pos.y, pos.z);
            ServerPlayNetworking.send(player, new AnchorListS2C(false, entry.getKey(), pos, label));
        }
    }

    /**
     * 清除指定玩家的所有锚点盔甲架，并释放对应配额。
     *
     * @param playerUuid 玩家UUID
     * @param server     服务端实例
     * @return 清除的锚点数量
     */
    public static int clearAnchorsForPlayer(UUID playerUuid, MinecraftServer server) {
        int count = 0;
        Level world = server.getLevel(Level.OVERWORLD);
        if (world == null) return 0;
        for (Map.Entry<UUID, UUID> entry : armorStandOwner.entrySet().stream().toList()) {
            if (entry.getValue().equals(playerUuid)) {
                UUID standId = entry.getKey();
                Entity stand = world.getEntity(standId);
                if (stand != null) {
                    stand.remove(Entity.RemovalReason.DISCARDED);
                }
                armorStandOwner.remove(standId);
                armorStandSpawnTick.remove(standId);
                count++;
            }
        }
        if (count > 0) {
            for (int i = 0; i < count; i++) {
                configManager.removeActiveParrot(playerUuid);
            }
        }
        return count;
    }

    // ========== 初始化 ==========
    /**
     * 千里眼核心系统的初始化入口。
     * <p>
     * 依次完成以下注册：
     * <ol>
     *   <li>物品注册（ClairvoyanceItem）并添加到创造模式工具物品组</li>
     *   <li>全局配置的客户端请求与OP更新广播（RequestGlobalConfig / UpdateGlobalConfig）</li>
     *   <li>手动标记/取消标记（MarkEntity / UnmarkEntity）</li>
     *   <li>观看时长计时与每日次数消耗（ServerTick）</li>
     *   <li>退出观看、选择观看实体（ExitView / SelectView）</li>
     *   <li>受伤强制退出（ALLOW_DAMAGE）</li>
     *   <li>过期/死亡/超出范围标记清理（ServerTick）</li>
     *   <li>自动标记：实体注视手持千里眼的玩家（ServerTick，每5tick）</li>
     *   <li>盔甲架锚点放置（PlaceParrot）</li>
     *   <li>锚点粒子广播 + 实体扫描标记 + 超时销毁（ServerTick）</li>
     *   <li>玩家阶段同步（ServerTick，每秒）</li>
     *   <li>锚点死亡清理（AFTER_DEATH）</li>
     * </ol>
     *
     * @param configManager 全局配置管理器
     */
    public static void initialize(GlobalConfigManager configManager) {
        Evil_Eyes.configManager = configManager;
        WallEyeManager.register();
        ServerTickEvents.END_SERVER_TICK.register(WallEyeManager::tick);


//        SelectView.register();      // 客户端到服务端
//        MarkEntityC2S.register();      // 客户端到服务端
//        ExitViewC2S.register();        // 客户端到服务端
//        ForceExitViewS2C.register();   // 客户端到服务端

        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monvhua", "clairvoyance");
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item.Properties settings = new Item.Properties()
                .setId(key)
                .stacksTo(1);
        CLAIRVOYANCE_ITEM = new ClairvoyanceItem(settings);


        Registry.register(BuiltInRegistries.ITEM, id, CLAIRVOYANCE_ITEM);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(CLAIRVOYANCE_ITEM));



        // 处理客户端请求全局配置
        ServerPlayNetworking.registerGlobalReceiver(RequestGlobalConfigC2S.ID, (packet, context) -> {
            ServerPlayer player = context.player();
            String configJson = configManager.getConfigJson(); // 你需要实现这个方法，将当前配置序列化为 JSON
            ServerPlayNetworking.send(player, new GlobalConfigS2C(configJson));
        });

// 处理客户端更新配置（仅允许 OP 或创造模式玩家执行）
        ServerPlayNetworking.registerGlobalReceiver(UpdateGlobalConfigC2S.ID, (packet, context) -> {
            ServerPlayer player = context.player();
            // 权限检查：建议只允许服主或拥有特定权限的玩家修改
            if (!player.hasPermissions(2)) {
                player.displayClientMessage(Component.literal("§c你没有权限修改全局配置"), true);
                return;
            }
            // 更新配置管理器中的数据
            configManager.updateConfig(
                    packet.stage(),
                    packet.dailyLimit(),
                    packet.maxMarks(),
                    packet.minScore(),
                    packet.maxScore(),
                    packet.markExpireSeconds(),
                    packet.parrotDailyLimit(),
                    packet.uiDrainRate(),
                    packet.watchDrainRate(),
                    packet.regenRate()
            );
            // 保存配置到文件（如果需要持久化）
            configManager.save();
            // 广播给所有在线玩家
            String newConfigJson = configManager.getConfigJson();
            GlobalConfigS2C configPacket = new GlobalConfigS2C(newConfigJson);
            for (ServerPlayer onlinePlayer : player.getServer().getPlayerList().getPlayers()) {
                ServerPlayNetworking.send(onlinePlayer, configPacket);
            }
            player.displayClientMessage(Component.literal("§a全局配置已更新"), true);
        });



        // 1. 手动标记/取消标记（不消耗每日次数）
        ServerPlayNetworking.registerGlobalReceiver(ClairvoyanceUiStateC2S.ID, (payload, context) -> {
            CameraWatchManager.setUiState(context.player(), payload.open(), payload.previewCount(), payload.hovered(), payload.expanded());
        });

        ServerPlayNetworking.registerGlobalReceiver(RequestAnchorListC2S.ID, (payload, context) -> {
            ServerPlayer player = context.player();
            syncAnchorListToClient(player);
            syncSignedItemListToClient(player);
            syncUnmarkCooldownListToClient(player);
        });

        ServerPlayNetworking.registerGlobalReceiver(DeleteSignedItemC2S.ID, (payload, context) -> {
            ServerPlayer player = context.player();
            boolean removed = deleteSignedItemMark(player, payload.itemId());
            player.displayClientMessage(Component.literal(removed ? "\u00a7a\u5df2\u79fb\u9664\u7269\u54c1\u6807\u8bb0" : "\u00a7c\u672a\u627e\u5230\u7269\u54c1\u6807\u8bb0"), true);
        });

        ServerPlayNetworking.registerGlobalReceiver(ClearUnmarkCooldownC2S.ID, (payload, context) -> {
            ServerPlayer player = context.player();
            clearUnmarkCooldown(player.getUUID(), payload.entityUuid());
            syncUnmarkCooldownListToClient(player);
            player.displayClientMessage(Component.literal("\u00a7a\u5df2\u5237\u65b0\u5220\u9664\u51b7\u5374"), true);
        });

        ServerPlayNetworking.registerGlobalReceiver(MarkEntityC2S.ID, (payload, context) -> {
            ServerPlayer player = context.player();
            Level world = player.level();
            Entity target = world.getEntity(payload.entityId());
            if (WallEyeManager.inMode(player) || player.getMainHandItem().getItem() != CLAIRVOYANCE_ITEM) return;
            if (!canMarkTarget(target)) {
                player.displayClientMessage(Component.literal("§c只能标记带有 player tag 的玩家或生物"), true);
                return;
            }

            int stage = getPlayerStage(player, configManager);
            int maxMarks = configManager.getStageConfig(stage).maxMarks();
            if (getCurrentMarkCount(player.getUUID()) >= maxMarks) {
                player.displayClientMessage(Component.literal("§c已达当前阶段最大标记数量 (" + maxMarks + ")"), true);
                return;
            }

            Map<UUID, Long> marks = playerMarkedEntities.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());
            UUID targetUuid = target.getUUID();
            long now = world.getGameTime();

            if (marks.containsKey(targetUuid)) {
                marks.remove(targetUuid);
                addUnmarkCooldown(player.getUUID(), targetUuid, world.getGameTime() + COOLDOWN_TICKS);
                player.displayClientMessage(Component.literal("§e已取消标记 " + tag_pitch.entityDisplayName(target)), true);
                sendMarkedListToClient(player, marks, maxMarks);
                syncUnmarkCooldownListToClient(player);
            } else {
                if (marks.size() >= MAX_MARKED_ENTITIES) {
                    player.displayClientMessage(Component.literal("§c标记已达绝对上限 (" + MAX_MARKED_ENTITIES + " 个)"), true);
                    return;
                }
                long expire = now + INITIAL_MARK_TICKS; // 2秒
                marks.put(targetUuid, expire);
                player.displayClientMessage(Component.literal("§a你感觉 " + tag_pitch.entityDisplayName(target) + " 在§6注视§r你"), true);
                sendMarkedListToClient(player, marks, maxMarks);
            }
        });

// 1.5 手动取消标记（从GUI点击删除）
        ServerPlayNetworking.registerGlobalReceiver(UnmarkEntityC2S.ID, (payload, context) -> {
            ServerPlayer player = context.player();
            UUID targetUuid = payload.entityUuid();
            Map<UUID, Long> marks = playerMarkedEntities.get(player.getUUID());
            if (marks == null || !marks.containsKey(targetUuid)) return;
            marks.remove(targetUuid);
            addUnmarkCooldown(player.getUUID(), targetUuid, player.level().getGameTime() + COOLDOWN_TICKS);
            int stage = getPlayerStage(player, configManager);
            int maxMarks = configManager.getStageConfig(stage).maxMarks();
            sendMarkedListToClient(player, marks, maxMarks);
            syncUnmarkCooldownListToClient(player);
            player.displayClientMessage(Component.literal("§e已移除标记"), true);
        });

// 2. 观看计时消耗每日次数 + 超时强制退出
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            long now = server.getLevel(Level.OVERWORLD).getGameTime();
            // 遍历副本避免并发修改
            for (Map.Entry<UUID, WatchingInfo> entry : watchingPlayers.entrySet().stream().toList()) {
                UUID playerUuid = entry.getKey();
                WatchingInfo info = entry.getValue();
                ServerPlayer player = server.getPlayerList().getPlayer(playerUuid);
                if (player == null) continue;

                int stage = getPlayerStage(player, configManager);
                int requiredTicks = configManager.getStageConfig(stage).watchRequiredTicks();
                long elapsed = now - info.startTick;

                if (Boolean.getBoolean("monvhua.clairvoyance.legacyTimeout") && elapsed >= requiredTicks) {
                    if (!info.counted) {
                        // 第一次达到时长，扣除每日次数
                        player.displayClientMessage(Component.literal("§e魔力流失，观看消耗次数"), true);
                        info.counted = true;
                    }
                    // 无论是否已扣除，只要达到时长就强制退出观看
                    CameraWatchManager.stopWatching(player, server);
                    ServerPlayNetworking.send(player, new ForceExitViewS2C());
                    watchingPlayers.remove(playerUuid);
                    player.displayClientMessage(Component.literal("§8头昏脑胀，看来只能看到这了"), true);
                }
            }
        });

        // 3. 退出观看
        ServerPlayNetworking.registerGlobalReceiver(ExitViewC2S.ID, (payload, context) -> {
            ServerPlayer player = context.player();
            if (WallEyeManager.stopWatch(player)) return;
            playerMarkedEntities.remove(player.getUUID());
            CameraWatchManager.stopWatching(player, player.getServer());
            watchingPlayers.remove(player.getUUID());
            ServerPlayNetworking.send(player, new ForceExitViewS2C());
            player.displayClientMessage(Component.literal("§e已退出观看"), true);
        });

        // 4. 选择观看实体（需在锚点30格范围内）
        ServerPlayNetworking.registerGlobalReceiver(SelectView.ID, (payload, context) -> {
            ServerPlayer player = context.player();
            if (WallEyeManager.inMode(player) || WallEyeManager.busy(player)) return;
            UUID selected = payload.entityUuid();
            Map<UUID, Long> marks = playerMarkedEntities.get(player.getUUID());
            if (marks == null || !marks.containsKey(selected)) return;
            Long expire = marks.get(selected);
            if (expire == null || expire <= player.level().getGameTime()) return;

            // 检查被观看实体是否在锚点30格范围内或自身30格范围内（自动标记同理）
            Entity targetEntity = player.level().getEntity(selected);
            if (targetEntity == null) return;
            if (!canMarkTarget(targetEntity)) {
                marks.remove(selected);
                syncMarkedListToClient(player);
                player.displayClientMessage(Component.literal("搂c鐩爣涓嶅彲琚崈閲岀溂瑙傜湅"), true);
                return;
            }
            boolean nearAnchor = targetEntity.distanceToSqr(player) < ANCHOR_RANGE_SQ;
            if (!nearAnchor) {
                for (Map.Entry<UUID, UUID> entry : armorStandOwner.entrySet()) {
                    if (!entry.getValue().equals(player.getUUID())) continue;
                    Entity anchor = player.level().getEntity(entry.getKey());
                    if (anchor != null && anchor.isAlive() && targetEntity.distanceToSqr(anchor) < ANCHOR_RANGE_SQ) {
                        nearAnchor = true;
                        break;
                    }
                }
            }
            if (!nearAnchor) {
                player.displayClientMessage(Component.literal("§c目标不在任何锚点30格范围内"), true);
                return;
            }
            watchingPlayers.remove(player.getUUID());
            watchingPlayers.put(player.getUUID(), new WatchingInfo(selected, player.level().getGameTime()));

            // 根据玩家偏好选择观看系统
            String mode = com.kuilunfuzhe.monvhua.MonvhuaMod.getClairvoyanceViewMode(player.getUUID());
            if ("legacy".equals(mode)) {
                // 旧系统：通知客户端使用本地盔甲架相机
                ServerPlayNetworking.send(player, new SelectView(selected));
            } else {
                // 新系统（默认）：服务端 CameraWatch
                CameraWatchManager.startWatching(player, selected, player.getServer());
            }
        });

        // 5. 受伤退出
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer player) {
                if (playerMarkedEntities.containsKey(player.getUUID())) {
                    playerMarkedEntities.remove(player.getUUID());
                    CameraWatchManager.stopWatching(player, player.getServer());
                    ServerPlayNetworking.send(player, new ForceExitViewS2C());
                    player.displayClientMessage(Component.literal("§c受到攻击，观看中断"), true);
                }
            }
            return true;
        });

        // 6. 清理过期标记、死亡实体和超出范围实体
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            long now = server.getLevel(Level.OVERWORLD).getGameTime();
            boolean periodicSync = server.getTickCount() % 40 == 0;
            for (Map.Entry<UUID, Map<UUID, Long>> playerEntry : playerMarkedEntities.entrySet()) {
                UUID playerUuid = playerEntry.getKey();
                Map<UUID, Long> marks = playerEntry.getValue();
                ServerPlayer player = server.getPlayerList().getPlayer(playerUuid);
                boolean changed = false;
                // 获取该玩家超出范围的追踪表
                Map<UUID, Long> outRange = outOfRangeSince.computeIfAbsent(playerUuid, k -> new ConcurrentHashMap<>());
                Iterator<Map.Entry<UUID, Long>> it = marks.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<UUID, Long> entry = it.next();
                    UUID entityUuid = entry.getKey();
                    long expire = entry.getValue();
                    Entity entity = server.getLevel(Level.OVERWORLD).getEntity(entityUuid);
                    if (expire <= now || !canMarkTarget(entity)) {
                        it.remove();
                        changed = true;
                        outRange.remove(entityUuid);
                        continue;
                    }
                    // 超出范围检测（仅当玩家在线时）
                    if (player != null && entity != null) {
                        boolean inRange = entity.distanceToSqr(player) < ANCHOR_RANGE_SQ;
                        // 检查是否在锚点30格内
                        if (!inRange) {
                            for (Map.Entry<UUID, UUID> ae : armorStandOwner.entrySet()) {
                                if (!ae.getValue().equals(playerUuid)) continue;
                                Entity anchor = server.getLevel(Level.OVERWORLD).getEntity(ae.getKey());
                                if (anchor != null && anchor.isAlive() && entity.distanceToSqr(anchor) < ANCHOR_RANGE_SQ) {
                                    inRange = true;
                                    break;
                                }
                            }
                        }
                        if (inRange) {
                            outRange.remove(entityUuid);
                        } else {
                            Long since = outRange.get(entityUuid);
                            if (since == null) {
                                outRange.put(entityUuid, now);
                            } else if (now - since >= TICKS_PER_SECOND) {
                                it.remove();
                                changed = true;
                                outRange.remove(entityUuid);
                            }
                        }
                    }
                }
                // 清理该玩家空的追踪表
                if (outRange.isEmpty()) {
                    outOfRangeSince.remove(playerUuid);
                }
                if ((changed || periodicSync) && player != null) {
                    int stage = getPlayerStage(player, configManager);
                    int maxMarks = configManager.getStageConfig(stage).maxMarks();
                    sendMarkedListToClient(player, marks, maxMarks);
                }
            }
            playerMarkedEntities.entrySet().removeIf(entry -> entry.getValue().isEmpty());
            pruneUnmarkCooldowns(now);
        });

        // 7. 自动标记：实体看向手持千里眼的玩家（注视检测）
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 5 != 0) return; // 每5tick（0.25秒）执行一次，降低开销
            Level world = server.getLevel(Level.OVERWORLD);
            if (world == null) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (WallEyeManager.inMode(player) || !hasClairvoyanceItem(player)) continue;
                int stage = getPlayerStage(player, configManager);
                int maxMarks = configManager.getStageConfig(stage).maxMarks();
                Map<UUID, Long> marks = playerMarkedEntities.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());
                double range = ANCHOR_RANGE;
                AABB searchBox = player.getBoundingBox().inflate(range);
                for (Entity entity : world.getEntities(player, searchBox, e ->
                        canMarkTarget(e) && e != player)) {
                    boolean alreadyMarked = marks.containsKey(entity.getUUID());
                    if (isUnmarkCoolingDown(player.getUUID(), entity.getUUID(), world.getGameTime())) continue;
                    if (!hasLineOfSight(entity, player)) continue;
                    Vec3 toPlayer = player.position().subtract(entity.position()).normalize();
                    Vec3 entityLook = entity.getViewVector(1.0f);
                    // 点积>0.5表示实体视线与玩家方向夹角<60°，即实体大致在看向玩家
                    if (entityLook.dot(toPlayer) < 0.5) continue;
                    long now = world.getGameTime();
                    syncGazeAlert(player, entity, GAZE_ALERT_TYPE_PLAYER, now);
                    if (alreadyMarked) continue;
                    if (getCurrentMarkCount(player.getUUID()) >= maxMarks) continue;
                    marks.put(entity.getUUID(), now + configuredMarkExpireTicks(stage));
                    sendMarkedListToClient(player, marks, maxMarks);
                    player.displayClientMessage(Component.literal(tag_pitch.entityDisplayName(entity) + "在注视着你"), true);
                }
            }
        });

        // ==================== 盔甲架锚点功能 ====================
        ServerPlayNetworking.registerGlobalReceiver(PlaceParrotC2S.ID, (packet, context) -> {
            ServerPlayer player = context.player();
            if (WallEyeManager.inMode(player)) return;
            Level world = player.level();
            Vec3 pos = packet.pos();

//            LOGGER.info("收到放置盔甲架请求，玩家：{}，位置：{}", player.getName().getString(), pos);
            BlockPos blockPos = BlockPos.containing(pos);
            if (!world.getBlockState(blockPos).isAir() && !world.getBlockState(blockPos).canBeReplaced()) {
                player.displayClientMessage(Component.literal("§c位置不可用"), true);
                return;
            }

            int stage = getPlayerStage(player, configManager);
            int maxMarks = configManager.getStageConfig(stage).maxMarks();
            if (getCurrentMarkCount(player.getUUID()) >= maxMarks) {
                player.displayClientMessage(Component.literal("§c已达当前阶段最大总标记数 (" + maxMarks + ")"), true);
                return;
            }
            if (!configManager.canPlaceParrot(player.getUUID(), stage)) {
                player.displayClientMessage(Component.literal("§c今日放置锚点次数已达上限"), true);
//                LOGGER.warn("放置被拒绝：次数或活跃数达上限");
                return;
            }

            ArmorStand armorStand = new ArmorStand(EntityType.ARMOR_STAND, world);
            armorStand.setPos(pos.x, pos.y, pos.z);
            float angle = 90.0F; // 角度制，需转弧度
            Rotations rotation = new Rotations((float)Math.toRadians(angle), 0.0F, 0.0F);
// 先设置所有属性（包括反射设置小体型）
            armorStand.getAttribute(Attributes.SCALE).setBaseValue(0.3);   // 缩小到30%
            armorStand.setNoBasePlate(true);
            armorStand.setShowArms(false);
            armorStand.setNoGravity(true);
            armorStand.setSilent(true);
            armorStand.setInvulnerable(false);
            armorStand.setInvisible(false);
            armorStand.setCustomName(Component.literal("clairvoyance_evil_eyes"));
            armorStand.setCustomNameVisible(false);
            armorStand.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1.0);
            armorStand.setHealth(1.0f);
//            armorStand.setMarker(true);
// 反射设置小体型
            try {
                Method setSmall = ArmorStand.class.getDeclaredMethod("setSmall", boolean.class);
                setSmall.setAccessible(true);
                setSmall.invoke(armorStand, true);
            } catch (Exception e) {
//                LOGGER.warn("无法设置小体型", e);
            }
// 只生成一次
            if (!world.addFreshEntity(armorStand)) {
//                LOGGER.error("盔甲架生成失败！");
                player.displayClientMessage(Component.literal("§c锚点生成失败"), true);
                return;
            }
// 生成成功后记录
            UUID standUuid = armorStand.getUUID();
            UUID ownerUuid = player.getUUID();
            armorStandOwner.put(standUuid, ownerUuid);
            armorStandSpawnTick.put(standUuid, world.getGameTime());
            configManager.recordPlaceParrot(ownerUuid, stage);
            syncAnchorListToClient(player);
            player.displayClientMessage(Component.literal("§a锚点已放置"), true);
//            LOGGER.info("盔甲架 {} 已生成，存活: {}", standUuid, armorStand.isAlive());



        });

        // ==================== 盔甲架锚点扫描逻辑（增加视线检测） ====================
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Level world = server.getLevel(Level.OVERWORLD);
            if (world == null) return;
            // 在扫描循环中，对每个活着的盔甲架：
            particleTickCounter++;
            if (particleTickCounter % 10 == 0) { // 每 10 tick 发送一次（0.5秒）
                for (UUID standId : armorStandOwner.keySet()) {
                    Entity stand = world.getEntity(standId);
                    if (stand == null || !stand.isAlive()) continue;
                    // 计算胸口位置：盔甲架位置 + 向上 0.6 格（因为小体型时胸口较低，可调整）
                    Vec3 chestPos = stand.position().add(0, 0.6, 0);
                    // 发送给附近玩家（以盔甲架为中心半径 64 格内）
                    // 广播给所有附近玩家
                    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                        if (player.distanceToSqr(stand) < PARTICLE_BROADCAST_RANGE_SQ) { // 64格半径
                            ServerPlayNetworking.send(player, new AnchorParticleS2C(standId, chestPos, 0));
                            ServerPlayNetworking.send(player, new AnchorParticleS2C(standId, chestPos, 1));
                        }
                    }
                    // 也可广播给所有玩家，根据需要
                }
            }


            for (UUID standId : armorStandOwner.keySet().stream().toList()) {
                Entity stand = world.getEntity(standId);
                if (stand == null || !stand.isAlive()) {
                    if (stand != null) sendExplosionToNearbyPlayers(stand, server);
                    UUID owner = armorStandOwner.remove(standId);
                    if (owner != null) configManager.removeActiveParrot(owner);
                    armorStandSpawnTick.remove(standId);
                    continue;
                }

                // 在遍历 armorStandOwner 的循环中，检查超时
                Long spawnTick = armorStandSpawnTick.get(standId);
                if (spawnTick != null && world.getGameTime() - spawnTick >= ANCHOR_TIMEOUT_TICKS) { // 3600tick=180秒=3分钟，到期销毁锚点
                    sendExplosionToNearbyPlayers(stand, server);

                    stand.remove(Entity.RemovalReason.DISCARDED);   // 销毁盔甲架
                    UUID owner = armorStandOwner.remove(standId);
                    if (owner != null) configManager.removeActiveParrot(owner);
                    armorStandSpawnTick.remove(standId);
                    // 可选：通知玩家
                    ServerPlayer player = server.getPlayerList().getPlayer(owner);
                    if (player != null) player.displayClientMessage(Component.literal("§c锚点已失去联系"), true);
                    continue; // 跳过后续扫描
                }

                UUID ownerId = armorStandOwner.get(standId);
                if (ownerId == null) continue;
                ServerPlayer owner = server.getPlayerList().getPlayer(ownerId);
                if (owner == null) continue;

                Map<UUID, Long> marks = playerMarkedEntities.computeIfAbsent(ownerId, k -> new ConcurrentHashMap<>());
                int stage = getPlayerStage(owner, configManager);
                int maxMarks = configManager.getStageConfig(stage).maxMarks();

                double range = ANCHOR_RANGE;
                AABB searchBox = stand.getBoundingBox().inflate(range);
                List<LivingEntity> nearby = world.getEntitiesOfClass(LivingEntity.class, searchBox,
                        e -> canMarkTarget(e) && e != owner && e != stand);

                for (LivingEntity living : nearby) {
                    boolean alreadyMarked = marks.containsKey(living.getUUID());
                    if (isUnmarkCoolingDown(ownerId, living.getUUID(), world.getGameTime())) continue;

                    // 1. 视线检测：从实体眼睛到盔甲架是否有遮挡
                    if (!hasLineOfSight(living, stand)) continue;

                    // 2. 方向检测：实体是否面向盔甲架（点积 > 0.5 表示大致看向目标）
                    Vec3 toStand = stand.position().subtract(living.getEyePosition()).normalize();
                    Vec3 lookVec = living.getViewVector(1.0f);
                    if (lookVec.dot(toStand) < 0.5) continue;

                    // 通过检测，标记该实体
                    long now = world.getGameTime();
                    syncGazeAlert(owner, living, GAZE_ALERT_TYPE_ANCHOR, now);
                    if (alreadyMarked) continue;
                    if (getCurrentMarkCount(ownerId) >= maxMarks) continue;
                    long expire = now + configuredMarkExpireTicks(stage);
                    marks.put(living.getUUID(), expire);
                    sendMarkedListToClient(owner, marks, maxMarks);
                    owner.displayClientMessage(Component.literal("§a[锚点] " + tag_pitch.entityDisplayName(living) + " 在注视着你"), true);
                }
            }
        });

        // 在 Evil_Eyes.initialize 末尾添加
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % TICKS_PER_SECOND == 0) { // 每秒同步一次阶段
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    int stage = getPlayerStage(player, configManager);
                    ServerPlayNetworking.send(player, new PlayerStageS2C(stage));
                }
            }
        });

        // 全局锚点死亡处理器（替代之前的逐个注册方式，避免监听器泄漏）
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof ArmorStand)) return;
            UUID standId = entity.getUUID();
            if (!armorStandOwner.containsKey(standId)) return;
            UUID ownerId = armorStandOwner.remove(standId);
            armorStandSpawnTick.remove(standId);
            if (ownerId != null) {
                configManager.removeActiveParrot(ownerId);
            }
            MinecraftServer server = entity.getServer();
            if (server != null) sendExplosionToNearbyPlayers(entity, server);
        });
    }

}
