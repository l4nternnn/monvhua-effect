package com.kuilunfuzhe.monvhua.item.through;

import com.kuilunfuzhe.monvhua.config.GlobalConfigManager;
import com.kuilunfuzhe.monvhua.item.config.ThroughConfig;
import com.kuilunfuzhe.monvhua.network.through.ThroughStateS2CPacket;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 虚化魔法，右键长按进入隐秘（隐身）状态。
 * 核心机制：使用后先进入准备阶段（施加失明/黑暗效果），
 * 延迟一定时间后获得隐身效果；松开右键或条件不满足时退出隐秘。
 * 特色：根据玩家阶段的速度修正、心跳音效、客户端状态同步。
 */
public class ThroughItem extends Item {
    /** 隐秘物品的注册ID */
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("monvhua", "through");
    /** 心跳音效的注册ID，隐秘状态下周期性播放，模拟紧张氛围 */
    public static final ResourceLocation HEART_SOUND_ID = ResourceLocation.fromNamespaceAndPath("monvhua", "heart");
    /** 隐秘速度修正器的ID，用于给隐秘状态的玩家施加移动速度倍率 */
    public static final ResourceLocation SPEED_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("monvhua", "secrecy_speed_multiplier");
    /** 隐秘物品单例，在initialize()中赋值 */
    public static ThroughItem THROUGH_ITEM;
    /** 心跳音效事件，在initialize()中注册 */
    public static SoundEvent HEART_SOUND;

    /** -1表示无限时长药水效果 */
    private static final int INFINITE_DURATION = -1;
    /** 心跳音效播放间隔（tick），40 tick ≈ 2秒 */
    private static final int HEART_SOUND_INTERVAL_TICKS = 40;
    /** 心跳音效最大音量 */
    private static final float HEART_SOUND_MAX_VOLUME = 1.2F;
    /** 沉默标签，有此标签的玩家无法使用隐秘物品 */
    private static final String SILENCED_TAG = "Silenced";
    /** 等待消失的玩家映射：UUID → 世界时间（tick），到达时间后施加隐身效果 */
    private static final Map<UUID, Long> VANISH_PENDING_TICKS = new ConcurrentHashMap<>();
    /** 心跳音效倒计时：UUID → 剩余tick数，为0时播放音效并重置 */
    private static final Map<UUID, Integer> HEART_SOUND_TICKS = new ConcurrentHashMap<>();
    /** 当前处于隐秘状态的玩家集合 */
    private static final Set<UUID> ACTIVE_SECRECY = ConcurrentHashMap.newKeySet();
    /** 正在退出隐秘状态的玩家集合，用于tick循环中跳过处理 */
    private static final Set<UUID> EXITING_SECRECY = ConcurrentHashMap.newKeySet();
    /** 已完成延迟并进入隐身，可尝试穿墙的玩家 */
    private static final Set<UUID> PHASE_READY = ConcurrentHashMap.newKeySet();
    /** 通过脚部射线检测后，短暂开启 noClip 以尝试进入墙体的玩家 */
    private static final Set<UUID> PHASE_ATTEMPTING = ConcurrentHashMap.newKeySet();
    /** 已经进入墙体内部的穿墙锁定玩家 */
    private static final Set<UUID> PHASE_LOCKED = ConcurrentHashMap.newKeySet();
    /** 松开使用键或被沉默后滞留在墙体内的玩家，保留锁视角/无重力/碰撞穿透，但允许窒息伤害 */
    private static final Set<UUID> PHASE_STALLED = ConcurrentHashMap.newKeySet();
    /** 穿墙尝试剩余 tick，超时未进入墙体则取消 noClip */
    private static final Map<UUID, Integer> PHASE_ATTEMPT_TICKS = new ConcurrentHashMap<>();
    /** 穿墙锁定时的固定视角 */
    private static final Map<UUID, RotationSnapshot> PHASE_LOCKED_ROTATIONS = new ConcurrentHashMap<>();
    /** 进入穿墙前玩家原本的无重力状态，用于退出穿墙后恢复 */
    private static final Map<UUID, Boolean> PHASE_PREVIOUS_NO_GRAVITY = new ConcurrentHashMap<>();
    /** 穿墙黑名单方块，遇到这些方块时不允许开始穿墙 */
    private static final Set<ResourceLocation> PHASE_BLACKLIST = Set.of(
            ResourceLocation.fromNamespaceAndPath("minecraft", "bedrock"),
            //Identifier.of("minecraft", "barrier"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "command_block"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "chain_command_block"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "repeating_command_block"),
            //Identifier.of("minecraft", "structure_block"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "jigsaw"),
            ResourceLocation.fromNamespaceAndPath("minecraft", "end_portal_frame")
    );
    /** 射线允许检测到的最大实体方块数量 */
    private static final int MAX_PHASE_BLOCKS = 3;
    /** 穿墙尝试窗口，避免玩家只是看着墙就永久 noClip */
    private static final int PHASE_ATTEMPT_MAX_TICKS = 30;
    /** 必须贴近墙体才开始穿墙尝试，避免远处墙体提前消耗尝试窗口 */
    private static final double PHASE_START_DISTANCE = 0.95D;
    /** 四条穿墙检测射线相对玩家中心的左右偏移，略小于玩家碰撞箱半宽 */
    private static final double PHASE_RAY_SIDE_OFFSET = 0.3D;
    /** 射线没有命中任何实体墙体，仅打到空气 */
    private static final double PHASE_RAY_NO_HIT = -1.0D;
    /** 单条射线近处命中的墙体过厚，整体否决穿墙 */
    private static final double PHASE_RAY_TOO_THICK = -2.0D;
    /** 单条射线命中黑名单方块，整体否决穿墙 */
    private static final double PHASE_RAY_BLOCKED = Double.MAX_VALUE;
    /** 远处障碍检测余量，防止头部刚穿完合法墙体后腿部立刻进入厚墙 */
    private static final double PHASE_OBSTRUCTION_CLEARANCE = 0.75D;
    /** 全局配置管理器，由外部在initialize()时注入 */
    private static GlobalConfigManager configManager;

    private record RotationSnapshot(float yaw, float pitch) {}

    private record PhaseRayResult(double firstSolidDistance, double exitDistance, int solidBlocks, boolean blocked, boolean tooThick) {
        private boolean hasSolid() {
            return firstSolidDistance >= 0.0D;
        }

        private boolean isNear() {
            return hasSolid() && firstSolidDistance <= PHASE_START_DISTANCE;
        }

        private boolean isValidNearWall() {
            return isNear() && !blocked && !tooThick;
        }

        private boolean isBlockingAtOrBefore(double distance) {
            return hasSolid() && firstSolidDistance <= distance && !isValidNearWall();
        }
    }

    public ThroughItem(Properties settings) {
        super(settings);
    }

    /**
     * 右键使用隐秘物品，进入隐秘准备状态。
     * 仅主手持有隐秘物品时生效；服务端检查Silenced标签和阶段配置后，
     * 若未处于隐秘状态则进入隐秘准备阶段（施加失明/黑暗，延迟后隐身）。
     */
    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !isHoldingSecrecy(user.getItemInHand(hand))) {
            return InteractionResult.PASS;
        }

        if (!world.isClientSide() && user instanceof ServerPlayer player) {
            if (!canUseSecrecy(player, true)) {
                return InteractionResult.FAIL;
            }
            if (PHASE_STALLED.contains(player.getUUID())) {
                resumePhaseLocked(player);
                user.startUsingItem(hand);
                return InteractionResult.SUCCESS;
            }
            user.startUsingItem(hand);
            if (isSecrecyActive(player)) {
                enterSecrecy(player); int stage = getPlayerStage(player);
                ThroughConfig config = ThroughConfig.getInstance();
                int delaySeconds = config.getVanishDelaySeconds(stage);
                player.displayClientMessage(Component.literal("§b正在集中精神..."+"("+delaySeconds+"秒)"), true);
            }
        } else {
            user.startUsingItem(hand);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * 使用过程中的每tick回调。
     * 服务端检查：若玩家尚未进入隐秘状态且满足条件，则自动进入隐秘。
     * 若玩家在使用过程中失去使用资格（如被添加Silenced标签），则强制停止使用。
     */
    @Override
    public void onUseTick(Level world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
        if (!world.isClientSide() && user instanceof ServerPlayer player && isSecrecyActive(player)) {
            if (!canUseSecrecy(player, true)) {
                player.releaseUsingItem();
                return;
            }
            enterSecrecy(player);
            player.displayClientMessage(Component.literal("§b正在集中精神..."), true);
        }
    }

    /**
     * 玩家停止使用物品时的回调（松开右键）。
     * 服务端调用exitSecrecy退出隐秘状态。
     */
    @Override
    public boolean releaseUsing(ItemStack stack, Level world, LivingEntity user, int remainingUseTicks) {
        if (!world.isClientSide() && user instanceof ServerPlayer player) {
            if (PHASE_LOCKED.contains(player.getUUID())) {
                enterPhaseStalled(player);
                return true;
            }
            exitSecrecy(player);
        }
        return true;
    }

    /** 物品最大使用时间（tick），72000 tick ≈ 60分钟，即几乎等同于无限使用 */
    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    /** 使用动作表现为拉弓姿势，与右键长按体感一致 */
    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    /**
     * 静态初始化：注册心跳音效、创建隐秘物品实例并注册到物品注册表，
     * 同时注册服务端tick事件处理隐秘状态的持续逻辑和消失延迟倒计时。
     * @param manager 全局配置管理器，用于读取各阶段的隐秘参数
     */
    public static void initialize(GlobalConfigManager manager) {
        configManager = manager;
        HEART_SOUND = Registry.register(BuiltInRegistries.SOUND_EVENT, HEART_SOUND_ID, SoundEvent.createVariableRangeEvent(HEART_SOUND_ID));
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ID);
        THROUGH_ITEM = new ThroughItem(new Item.Properties().setId(key).stacksTo(1));
        Registry.register(BuiltInRegistries.ITEM, ID, THROUGH_ITEM);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(THROUGH_ITEM));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            long now = server.overworld().getGameTime();
            Set<UUID> activePlayers = new HashSet<>();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (EXITING_SECRECY.remove(player.getUUID())) {
                    continue;
                }
                if (PHASE_STALLED.contains(player.getUUID())) {
                    tickPhaseStalled(player);
                    activePlayers.add(player.getUUID());
                    playHeartSound(player);
                    continue;
                }
                if (PHASE_LOCKED.contains(player.getUUID())) {
                    tickPhaseLocked(player);
                    activePlayers.add(player.getUUID());
                    playHeartSound(player);
                    continue;
                }
                if (PHASE_ATTEMPTING.contains(player.getUUID())) {
                    tickPhaseAttempting(player);
                } else if (PHASE_READY.contains(player.getUUID())) {
                    tickPhaseReady(player);
                }
                if (isSecrecyActive(player)) continue;
                if (!shouldContinueSecrecy(player)) {
                    exitSecrecy(player);
                    continue;
                }
                activePlayers.add(player.getUUID());
                playHeartSound(player);
            }
            HEART_SOUND_TICKS.keySet().removeIf(uuid -> {
                if (activePlayers.contains(uuid)) {
                    return false;
                }
                ServerPlayer player = server.getPlayerList().getPlayer(uuid);
                if (player != null) {
                    stopHeartSound(player);
                }
                return true;
            });

            Iterator<Map.Entry<UUID, Long>> iterator = VANISH_PENDING_TICKS.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<UUID, Long> entry = iterator.next();
                if (entry.getValue() > now) continue;
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player != null && shouldContinueSecrecy(player)) {
                    //开关隐身
                    //player.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, INFINITE_DURATION, 0, false, false, true));
                    PHASE_READY.add(player.getUUID());
                    syncSecrecyState(player, true, false, false);
                    player.displayClientMessage(Component.literal("§b精神集中..."), true);
                }
                iterator.remove();
            }
        });
    }

    /** 检查物品堆是否就是隐秘物品本身 */
    public static boolean isHoldingSecrecy(ItemStack stack) {
        return THROUGH_ITEM != null && stack.getItem() == THROUGH_ITEM;
    }

    /**
     * 获取玩家的阶段值（1-8），用于查询对应阶段的隐秘配置参数。
     * @return 阶段值，若配置管理器未初始化则默认返回1
     */
    public static int getPlayerStage(ServerPlayer player) {
        if (configManager == null) return 1;
        return com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes.getPlayerStage(player, configManager);
    }

    /**
     * 强制退出隐秘状态。
     * 清除玩家的消失等待、心跳计时、速度修正、隐身/失明/黑暗效果，
     * 并将玩家加入EXITING_SECRECY集合以在下一tick跳过处理。
     */
    public static void exitSecrecy(ServerPlayer player) {
        if (isSecrecyActive(player)) {
            return;
        }
        UUID uuid = player.getUUID();
        VANISH_PENDING_TICKS.remove(uuid);
        HEART_SOUND_TICKS.remove(uuid);
        stopHeartSound(player);
        ACTIVE_SECRECY.remove(uuid);
        EXITING_SECRECY.add(uuid);
        clearPhaseState(player);
        removeSpeedModifier(player);
        //player.removeStatusEffect(StatusEffects.INVISIBILITY);
        //player.removeStatusEffect(StatusEffects.BLINDNESS);
        //player.removeStatusEffect(StatusEffects.DARKNESS);
        syncSecrecyState(player, false, false, false);
    }

    private static void enterSecrecy(ServerPlayer player) {
        int stage = getPlayerStage(player);
        ThroughConfig config = ThroughConfig.getInstance();
        double speedMultiplier = config.getSpeedMultiplier(stage);
        int delaySeconds = config.getVanishDelaySeconds(stage);
        int delayTicks = delaySeconds * 20;

        ACTIVE_SECRECY.add(player.getUUID());
        applySpeedMultiplier(player, speedMultiplier);
        playHeartSound(player);
        EXITING_SECRECY.remove(player.getUUID());
        //player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, INFINITE_DURATION, 0, false, false, false));
        //player.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, INFINITE_DURATION, 0, false, false, false));
        //player.removeStatusEffect(StatusEffects.INVISIBILITY);
        syncSecrecyState(player, false, false, false);
        VANISH_PENDING_TICKS.put(player.getUUID(), player.level().getGameTime() + delayTicks);
    }

    private static boolean isSecrecyActive(ServerPlayer player) {
        UUID uuid = player.getUUID();
        return !ACTIVE_SECRECY.contains(uuid)
                && !VANISH_PENDING_TICKS.containsKey(uuid)
                && !hasSpeedModifier(player);
    }

    private static boolean hasPreparationEffects(ServerPlayer player) {
        return player.hasEffect(MobEffects.BLINDNESS)
                && player.hasEffect(MobEffects.DARKNESS);
    }

    private static boolean shouldContinueSecrecy(ServerPlayer player) {
        if (PHASE_STALLED.contains(player.getUUID())) {
            return isHoldingSecrecy(player.getMainHandItem()) && canUseSecrecy(player, false);
        }
        if (PHASE_LOCKED.contains(player.getUUID())) {
            return isHoldingSecrecy(player.getMainHandItem()) && canUseSecrecy(player, false);
        }
        return player.isUsingItem()
                && player.getUsedItemHand() == InteractionHand.MAIN_HAND
                && isHoldingSecrecy(player.getMainHandItem())
                && canUseSecrecy(player, false);
    }

    private static boolean canUseSecrecy(ServerPlayer player, boolean notify) {
        if (player.getTags().contains(SILENCED_TAG)) {
            if (notify) {
                player.displayClientMessage(Component.literal("§c受到干扰"), true);
            }
            return false;
        }

        int stage = getPlayerStage(player);
        if (ThroughConfig.getInstance().getVanishDelaySeconds(stage) < 0) {
            if (notify) {
                player.displayClientMessage(Component.literal("§c受到干扰"), true);
            }
            return false;
        }
        return true;
    }

    private static void applySpeedMultiplier(ServerPlayer player, double multiplier) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(SPEED_MODIFIER_ID);
        speed.addTransientModifier(new AttributeModifier(
                SPEED_MODIFIER_ID,
                Math.max(0.0D, multiplier) - 1.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        ));
    }

    private static void removeSpeedModifier(ServerPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SPEED_MODIFIER_ID);
        }
    }

    private static boolean hasSpeedModifier(ServerPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(SPEED_MODIFIER_ID);
    }

    private static void playHeartSound(ServerPlayer player) {
        UUID uuid = player.getUUID();
        int ticks = HEART_SOUND_TICKS.getOrDefault(uuid, 0);
        if (ticks > 0) {
            HEART_SOUND_TICKS.put(uuid, ticks - 1);
            return;
        }
        player.playNotifySound(HEART_SOUND, SoundSource.PLAYERS, HEART_SOUND_MAX_VOLUME, 1.0F);
        HEART_SOUND_TICKS.put(uuid, HEART_SOUND_INTERVAL_TICKS);
    }

    private static void stopHeartSound(ServerPlayer player) {
        player.connection.send(new ClientboundStopSoundPacket(HEART_SOUND_ID, SoundSource.PLAYERS));
    }

    private static void tickPhaseReady(ServerPlayer player) {
        if (!shouldContinueSecrecy(player)) {
            return;
        }
        if (!canAttemptPhase(player) || getPhaseWallDistance(player) > PHASE_START_DISTANCE) {
            return;
        }

        UUID uuid = player.getUUID();
        PHASE_ATTEMPTING.add(uuid);
        PHASE_ATTEMPT_TICKS.put(uuid, PHASE_ATTEMPT_MAX_TICKS);
        enablePhaseGravityLock(player);
        player.noPhysics = false;
        player.fallDistance = 0.0F;
        syncSecrecyState(player, true, true, false);
    }

    private static void tickPhaseAttempting(ServerPlayer player) {
        UUID uuid = player.getUUID();
        if (!shouldContinueSecrecy(player)) {
            PHASE_ATTEMPTING.remove(uuid);
            PHASE_ATTEMPT_TICKS.remove(uuid);
            restorePhaseGravityLock(player);
            player.noPhysics = false;
            syncSecrecyState(player, true, false, false);
            return;
        }

        player.noPhysics = false;
        player.fallDistance = 0.0F;
        zeroVerticalVelocity(player);
        clampPhaseHorizontalSpeed(player);

        if (isInsideWall(player)) {
            enterPhaseLocked(player);
            return;
        }

        int ticks = PHASE_ATTEMPT_TICKS.getOrDefault(uuid, 0) - 1;
        if (ticks <= 0) {
            PHASE_ATTEMPTING.remove(uuid);
            PHASE_ATTEMPT_TICKS.remove(uuid);
            restorePhaseGravityLock(player);
            player.noPhysics = false;
            syncSecrecyState(player, true, false, false);
            return;
        }
        PHASE_ATTEMPT_TICKS.put(uuid, ticks);
    }

    private static void enterPhaseLocked(ServerPlayer player) {
        UUID uuid = player.getUUID();
        PHASE_ATTEMPTING.remove(uuid);
        PHASE_ATTEMPT_TICKS.remove(uuid);
        PHASE_READY.remove(uuid);
        PHASE_STALLED.remove(uuid);
        PHASE_LOCKED.add(uuid);
        PHASE_LOCKED_ROTATIONS.put(uuid, new RotationSnapshot(player.getYRot(), player.getXRot()));
        enablePhaseGravityLock(player);
        player.noPhysics = false;
        player.fallDistance = 0.0F;
        syncSecrecyState(player, true, true, true);
        player.displayClientMessage(Component.literal("§b集中..."), true);
    }

    private static void tickPhaseLocked(ServerPlayer player) {
        if (!shouldContinueSecrecy(player)) {
            enterPhaseStalled(player);
            return;
        }

        player.noPhysics = false;
        player.fallDistance = 0.0F;
        enablePhaseGravityLock(player);
        zeroVerticalVelocity(player);
        applySpeedMultiplier(player, ThroughConfig.getInstance().getSpeedMultiplier(getPlayerStage(player)));
        restoreLockedRotation(player);
        constrainLockedVelocity(player);

        if (isInsideWall(player)) {
            return;
        }

        exitPhaseLocked(player);
        if (!shouldContinueSecrecy(player)) {
            exitSecrecy(player);
        }
    }

    private static void enterPhaseStalled(ServerPlayer player) {
        UUID uuid = player.getUUID();
        PHASE_LOCKED.remove(uuid);
        PHASE_ATTEMPTING.remove(uuid);
        PHASE_ATTEMPT_TICKS.remove(uuid);
        PHASE_READY.remove(uuid);
        PHASE_STALLED.add(uuid);
        PHASE_LOCKED_ROTATIONS.putIfAbsent(uuid, new RotationSnapshot(player.getYRot(), player.getXRot()));
        enablePhaseGravityLock(player);
        player.noPhysics = false;
        player.fallDistance = 0.0F;
        stopPhaseMovement(player);
        syncSecrecyState(player, true, true, true, true);
    }

    private static void tickPhaseStalled(ServerPlayer player) {
        player.noPhysics = false;
        player.fallDistance = 0.0F;
        enablePhaseGravityLock(player);
        restoreLockedRotation(player);
        stopPhaseMovement(player);

        if (isInsideWall(player)) {
            return;
        }
        exitSecrecy(player);
    }

    private static void resumePhaseLocked(ServerPlayer player) {
        UUID uuid = player.getUUID();
        PHASE_STALLED.remove(uuid);
        PHASE_READY.remove(uuid);
        PHASE_ATTEMPTING.remove(uuid);
        PHASE_ATTEMPT_TICKS.remove(uuid);
        PHASE_LOCKED.add(uuid);
        PHASE_LOCKED_ROTATIONS.putIfAbsent(uuid, new RotationSnapshot(player.getYRot(), player.getXRot()));
        enablePhaseGravityLock(player);
        player.noPhysics = false;
        player.fallDistance = 0.0F;
        stopPhaseMovement(player);
        syncSecrecyState(player, true, true, true, false);
        player.displayClientMessage(Component.literal("§b集中..."), true);
    }

    private static void exitPhaseLocked(ServerPlayer player) {
        UUID uuid = player.getUUID();
        PHASE_LOCKED.remove(uuid);
        PHASE_LOCKED_ROTATIONS.remove(uuid);
        restorePhaseGravityLock(player);
        PHASE_READY.add(uuid);
        player.noPhysics = false;
        syncSecrecyState(player, true, false, false);
    }

    private static void clearPhaseState(ServerPlayer player) {
        UUID uuid = player.getUUID();
        PHASE_READY.remove(uuid);
        PHASE_ATTEMPTING.remove(uuid);
        PHASE_LOCKED.remove(uuid);
        PHASE_STALLED.remove(uuid);
        PHASE_ATTEMPT_TICKS.remove(uuid);
        PHASE_LOCKED_ROTATIONS.remove(uuid);
        restorePhaseGravityLock(player);
        player.noPhysics = false;
    }

    private static boolean canAttemptPhase(ServerPlayer player) {
        return getPhaseWallDistance(player) != Double.MAX_VALUE;
    }

    private static double getPhaseWallDistance(ServerPlayer player) {
        Vec3 horizontalLook = getHorizontalLook(player);
        if (horizontalLook == null) {
            return Double.MAX_VALUE;
        }

        Vec3 right = new Vec3(horizontalLook.z, 0.0D, -horizontalLook.x).normalize();
        Vec3 feetLeft = new Vec3(player.getX(), player.getY() + 0.1D, player.getZ()).subtract(right.scale(PHASE_RAY_SIDE_OFFSET));
        Vec3 feetRight = new Vec3(player.getX(), player.getY() + 0.1D, player.getZ()).add(right.scale(PHASE_RAY_SIDE_OFFSET));
        Vec3 headLeft = new Vec3(player.getX(), player.getEyeY(), player.getZ()).subtract(right.scale(PHASE_RAY_SIDE_OFFSET));
        Vec3 headRight = new Vec3(player.getX(), player.getEyeY(), player.getZ()).add(right.scale(PHASE_RAY_SIDE_OFFSET));

        PhaseRayResult feetLeftResult = getPhaseRayWallResult(player, feetLeft, horizontalLook);
        PhaseRayResult feetRightResult = getPhaseRayWallResult(player, feetRight, horizontalLook);
        PhaseRayResult headLeftResult = getPhaseRayWallResult(player, headLeft, horizontalLook);
        PhaseRayResult headRightResult = getPhaseRayWallResult(player, headRight, horizontalLook);

        double phaseDistance = combinePhaseRayDistances(
                feetLeftResult,
                feetRightResult,
                headLeftResult,
                headRightResult
        );
        return phaseDistance;
    }

    private static double combinePhaseRayDistances(PhaseRayResult... results) {
        double farthestValidStartDistance = PHASE_RAY_NO_HIT;
        double farthestValidExitDistance = PHASE_RAY_NO_HIT;
        for (PhaseRayResult result : results) {
            if (result.isNear() && (result.blocked() || result.tooThick())) {
                return PHASE_RAY_BLOCKED;
            }
            if (result.isValidNearWall()) {
                farthestValidStartDistance = Math.max(farthestValidStartDistance, result.firstSolidDistance());
                farthestValidExitDistance = Math.max(farthestValidExitDistance, result.exitDistance());
            }
        }

        if (farthestValidStartDistance < 0.0D) {
            return PHASE_RAY_BLOCKED;
        }

        double obstructionLimit = farthestValidExitDistance + PHASE_OBSTRUCTION_CLEARANCE;
        for (PhaseRayResult result : results) {
            if (result.isBlockingAtOrBefore(obstructionLimit)) {
                return PHASE_RAY_BLOCKED;
            }
        }

        return farthestValidStartDistance;
    }

    private static PhaseRayResult getPhaseRayWallResult(ServerPlayer player, Vec3 start, Vec3 horizontalLook) {
        Set<BlockPos> checkedBlocks = new HashSet<>();
        int solidBlocks = 0;
        double firstSolidDistance = Double.MAX_VALUE;
        double maxDistance = (MAX_PHASE_BLOCKS * 2.0D) + PHASE_START_DISTANCE + PHASE_OBSTRUCTION_CLEARANCE;

        for (double distance = 0.1D; distance <= maxDistance; distance += 0.1D) {
            BlockPos pos = BlockPos.containing(start.add(horizontalLook.scale(distance)));
            if (!checkedBlocks.add(pos)) {
                continue;
            }

            BlockState state = player.level().getBlockState(pos);
            if (state.isAir() || state.getCollisionShape(player.level(), pos).isEmpty()) {
                if (solidBlocks > 0) {
                    return new PhaseRayResult(firstSolidDistance, distance, solidBlocks, false, false);
                }
                continue;
            }
            if (solidBlocks == 0) {
                firstSolidDistance = distance;
            }
            if (isPhaseBlacklisted(state)) {
                return new PhaseRayResult(firstSolidDistance, distance, solidBlocks + 1, true, false);
            }
            solidBlocks++;
            if (solidBlocks > MAX_PHASE_BLOCKS) {
                return new PhaseRayResult(firstSolidDistance, distance, solidBlocks, false, true);
            }
        }
        return solidBlocks > 0
                ? new PhaseRayResult(firstSolidDistance, maxDistance, solidBlocks, false, false)
                : new PhaseRayResult(PHASE_RAY_NO_HIT, PHASE_RAY_NO_HIT, 0, false, false);
    }

    private static Vec3 getHorizontalLook(ServerPlayer player) {
        Vec3 look = player.getViewVector(1.0F);
        Vec3 horizontalLook = new Vec3(look.x, 0.0D, look.z);
        if (horizontalLook.lengthSqr() < 1.0E-4D) {
            return null;
        }
        return horizontalLook.normalize();
    }

    private static boolean isPhaseBlacklisted(BlockState state) {
        return PHASE_BLACKLIST.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    private static boolean isInsideWall(ServerPlayer player) {
        var world = player.level();
        var box = player.getBoundingBox();
        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);

        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState state = world.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            VoxelShape shape = state.getCollisionShape(world, pos);
            if (shape.isEmpty()) {
                continue;
            }
            for (var shapeBox : shape.toAabbs()) {
                if (shapeBox.move(pos).intersects(box)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean shouldIgnorePhaseCollision(ServerPlayer player, BlockPos pos) {
        if (!shouldIgnorePhaseCollision(player)) {
            return false;
        }
        int feetY = BlockPos.containing(player.getX(), player.getY() + 0.05D, player.getZ()).getY();
        int headY = BlockPos.containing(player.getBoundingBox().maxX, player.getBoundingBox().maxY, player.getBoundingBox().maxZ).getY();
        return pos.getY() >= feetY && pos.getY() <= headY;
    }

    private static boolean shouldIgnorePhaseCollision(ServerPlayer player) {
        UUID uuid = player.getUUID();
        return PHASE_ATTEMPTING.contains(uuid) || PHASE_LOCKED.contains(uuid) || PHASE_STALLED.contains(uuid);
    }

    public static boolean isPhaseNoClip(ServerPlayer player) {
        UUID uuid = player.getUUID();
        return PHASE_ATTEMPTING.contains(uuid) || PHASE_LOCKED.contains(uuid);
    }

    public static boolean isPhaseLocked(ServerPlayer player) {
        return PHASE_LOCKED.contains(player.getUUID()) || PHASE_STALLED.contains(player.getUUID());
    }

    private static void enablePhaseGravityLock(ServerPlayer player) {
        PHASE_PREVIOUS_NO_GRAVITY.putIfAbsent(player.getUUID(), player.isNoGravity());
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
    }

    private static void restorePhaseGravityLock(ServerPlayer player) {
        Boolean previousNoGravity = PHASE_PREVIOUS_NO_GRAVITY.remove(player.getUUID());
        if (previousNoGravity != null) {
            player.setNoGravity(previousNoGravity);
        }
        player.fallDistance = 0.0F;
    }

    private static void zeroVerticalVelocity(ServerPlayer player) {
        Vec3 velocity = player.getDeltaMovement();
        if (velocity.y != 0.0D) {
            player.setDeltaMovement(velocity.x, 0.0D, velocity.z);
        }
    }

    private static void stopPhaseMovement(ServerPlayer player) {
        Vec3 velocity = player.getDeltaMovement();
        if (velocity.lengthSqr() != 0.0D) {
            player.setDeltaMovement(Vec3.ZERO);
        }
    }

    private static void clampPhaseHorizontalSpeed(ServerPlayer player) {
        Vec3 velocity = player.getDeltaMovement();
        double horizontalSpeedSquared = (velocity.x * velocity.x) + (velocity.z * velocity.z);
        double maxSpeed = getCurrentMovementSpeed(player);
        double maxSpeedSquared = maxSpeed * maxSpeed;
        if (horizontalSpeedSquared > maxSpeedSquared && horizontalSpeedSquared > 0.0D) {
            double scale = maxSpeed / Math.sqrt(horizontalSpeedSquared);
            player.setDeltaMovement(velocity.x * scale, velocity.y, velocity.z * scale);
        }
    }

    private static double getCurrentMovementSpeed(ServerPlayer player) {
        int stage = getPlayerStage(player);
        ThroughConfig config = ThroughConfig.getInstance();
        double speedMultiplier = config.getSpeedMultiplier(stage);
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed == null ? speedMultiplier : Math.max(0.0D, speedMultiplier);
    }

    public static void restoreLockedRotation(ServerPlayer player) {
        RotationSnapshot rotation = PHASE_LOCKED_ROTATIONS.get(player.getUUID());
        if (rotation == null) {
            return;
        }
        player.setYRot(rotation.yaw());
        player.setXRot(rotation.pitch());
    }

    private static void constrainLockedVelocity(ServerPlayer player) {
        RotationSnapshot rotation = PHASE_LOCKED_ROTATIONS.get(player.getUUID());
        if (rotation == null) {
            return;
        }
        double yawRadians = Math.toRadians(rotation.yaw());
        Vec3 forward = new Vec3(-Math.sin(yawRadians), 0.0D, Math.cos(yawRadians));
        Vec3 velocity = player.getDeltaMovement();
        double forwardSpeed = velocity.x * forward.x + velocity.z * forward.z;
        double maxSpeed = getCurrentMovementSpeed(player);
        forwardSpeed = Math.clamp(forwardSpeed, -maxSpeed, maxSpeed);
        player.setDeltaMovement(forward.scale(forwardSpeed));
    }

    private static void syncSecrecyState(ServerPlayer player, boolean invisible, boolean phaseNoClip, boolean phaseLocked) {
        syncSecrecyState(player, invisible, phaseNoClip, phaseLocked, false);
    }

    private static void syncSecrecyState(ServerPlayer player, boolean invisible, boolean phaseNoClip, boolean phaseLocked, boolean phaseStalled) {
        RotationSnapshot rotation = PHASE_LOCKED_ROTATIONS.get(player.getUUID());
        float yaw = rotation != null ? rotation.yaw() : player.getYRot();
        float pitch = rotation != null ? rotation.pitch() : player.getXRot();
        double speedMultiplier = ThroughConfig.getInstance().getSpeedMultiplier(getPlayerStage(player));
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(
                player,
                new ThroughStateS2CPacket(invisible, phaseNoClip, phaseLocked, phaseStalled, yaw, pitch, speedMultiplier, 0)
        );
    }
}
