package com.kuilunfuzhe.monvhua.features.hold_hands;

import com.kuilunfuzhe.monvhua.mixin.ServerPlayNetworkHandlerAccessor;
import com.kuilunfuzhe.monvhua.network.hold_hands.HoldHandsInputC2SPacket;
import com.kuilunfuzhe.monvhua.network.hold_hands.HoldHandsSyncS2CPacket;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HoldHandsManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(HoldHandsManager.class);
    private static final double BODY_ROTATE_START_ANGLE = 110.0D;
    private static final double BODY_ROTATE_MAX_ANGLE = 135.0D;
    private static final float HOLD_BODY_YAW_STEP = 5.0F;
    private static final double LINK_SLACK = 0.015D;
    private static final double RIGID_POSITION_EPSILON = 0.015D;
    private static final double RIGID_TELEPORT_EPSILON = 0.85D;
    private static final double TAUT_FORCE_START = 0.92D;
    private static final double TAUT_TARGET_DISTANCE_BIAS = 0.985D;
    private static final double FOLLOW_POSITION_STIFFNESS = 1.35D;
    private static final double FOLLOW_MAX_CORRECTION_SPEED = 2.15D;
    private static final double TAUT_POSITION_STIFFNESS = 1.75D;
    private static final double TAUT_MAX_SPEED = 3.10D;
    private static final double MUTUAL_POSITION_STIFFNESS = 1.05D;
    private static final double MUTUAL_MAX_CORRECTION_SPEED = 1.75D;
    private static final double MUTUAL_RELATIVE_DAMPING = 0.72D;
    private static final double MUTUAL_TAUT_RELATIVE_DAMPING = 0.88D;
    private static final double MUTUAL_TELEPORT_DISTANCE = 4.0D;
    private static final double ANCHOR_POSITION_STIFFNESS = 0.42D;
    private static final double ANCHOR_VELOCITY_ALPHA = 0.58D;
    private static final double ANCHOR_MAX_HORIZONTAL_SPEED = 1.35D;
    private static final double ANCHOR_MAX_VERTICAL_SPEED = 0.55D;
    private static final double ANCHOR_MAX_ACCELERATION = 0.26D;
    private static final double ANCHOR_PLAYER_STIFFNESS = 0.62D;
    private static final double ANCHOR_PLAYER_MAX_CORRECTION_SPEED = 0.72D;
    private static final double ANCHOR_PLAYER_VERTICAL_STIFFNESS = 0.28D;
    private static final double ANCHOR_PLAYER_MAX_VERTICAL_CORRECTION_SPEED = 0.16D;
    private static final double ANCHOR_PLAYER_TELEPORT_DISTANCE = 3.25D;
    private static final double ANCHOR_WALK_INPUT_SPEED = 0.215D;
    private static final double ANCHOR_SPRINT_INPUT_SPEED = 0.280D;
    private static final double ANCHOR_SNEAK_INPUT_SPEED = 0.055D;
    private static final double ANCHOR_FLY_VERTICAL_INPUT_SPEED = 0.14D;
    private static final double ANCHOR_JUMP_INPUT_SPEED = 0.18D;
    private static final double PAIR_INTENT_FILTER_ALPHA = 0.32D;
    private static final double PAIR_CENTER_STIFFNESS = 0.18D;
    private static final double PAIR_CENTER_MAX_MEASURED_CORRECTION = 0.08D;
    private static final double PAIR_MAX_HORIZONTAL_SPEED = 0.34D;
    private static final double PAIR_MAX_VERTICAL_SPEED = 0.18D;
    private static final double PAIR_MAX_ACCELERATION = 0.09D;
    private static final double PAIR_POSITION_DEADBAND = 0.055D;
    private static final double PAIR_POSITION_STIFFNESS = 0.64D;
    private static final double PAIR_MAX_CORRECTION_SPEED = 0.82D;
    private static final double PAIR_VERTICAL_STIFFNESS = 0.30D;
    private static final double PAIR_MAX_VERTICAL_CORRECTION_SPEED = 0.18D;
    private static final double PAIR_TELEPORT_DISTANCE = 7.0D;
    private static final int PAIR_TELEPORT_CONFIRM_TICKS = 4;
    private static final int BOOTSTRAP_TICKS = 6;
    private static final double BOOTSTRAP_INTENT_ALPHA = 0.72D;
    private static final double NORMAL_INTENT_ALPHA = 0.42D;
    private static final double BOOTSTRAP_MAX_IMPULSE = 0.65D;
    private static final double NORMAL_MAX_IMPULSE = 0.45D;
    private static final double BOOTSTRAP_MAX_ACCELERATION = 0.18D;
    private static final double NORMAL_MAX_ACCELERATION = 0.12D;
    private static final double BOOTSTRAP_MAX_CENTER_SPEED = 0.40D;
    private static final double NORMAL_MAX_CENTER_SPEED = 0.34D;
    // These are per-tick gains. Values intended for a seconds-based solver
    // (for example k=7, c=4.2) are unstable when applied directly to velocity
    // every Minecraft tick.
    private static final double SPRING_STIFFNESS = 0.32D;
    private static final double SPRING_DAMPING = 0.95D;
    private static final double RELATIVE_INPUT_GAIN = 0.32D;
    private static final double MAX_RELATIVE_CORRECTION = 0.80D;
    private static final double MAX_RELATIVE_SPEED = 2.0D;
    private static final double MAX_STRETCH = 1.20D;
    private static final double RELATIVE_POSITION_DEADBAND = 0.012D;
    private static final double RELATIVE_SPEED_DEADBAND = 0.018D;
    private static final double CENTER_VELOCITY_DEADBAND = 0.006D;
    private static final double SETTLE_POSITION_EPSILON = 0.03D;
    private static final double SETTLE_SPEED_EPSILON = 0.03D;
    private static final double MAX_PATH_CHECK_DISTANCE = 8.0D;
    private static final double TENSION_SPEED_WEIGHT = 0.18D;
    private static final int STRAIN_CONFIRM_TICKS = 10;
    private static final int TELEPORT_WAIT_TIMEOUT_TICKS = 40;
    private static final int RECOVERY_TICKS = 3;
    private static final int SYNC_INTERVAL_TICKS = 2;
    private static final int MAX_INPUT_SEQUENCE_JUMP = 240;
    private static final int PAIR_HISTORY_TICKS = 40;
    private static final int PAIR_VERTICAL_CONFIRM_TICKS = 3;
    private static final int PAIR_VERTICAL_RELEASE_TICKS = 5;
    private static final double FOLLOW_POSITION_STEP_DEADBAND = 0.20D;
    private static final double TAUT_POSITION_STEP_DEADBAND = 0.08D;
    private static final double FOLLOW_POSITION_MIN_STEP = 0.08D;
    private static final double FOLLOW_POSITION_MAX_STEP = 0.44D;
    private static final double TAUT_POSITION_MAX_STEP = 0.62D;
    private static final double SHARED_POINT_DEADBAND = 0.018D;
    private static final double SHARED_POINT_GROUNDED_Y_DEADBAND = 0.035D;
    private static final double SHARED_POINT_GROUNDED_ALPHA = 0.16D;
    private static final double SHARED_POINT_AIRBORNE_ALPHA = 0.55D;
    private static final double SHARED_POINT_FAST_DISTANCE = 0.50D;
    private static final double GROUNDED_ENDPOINT_MAX_LIFT = 0.28D;
    private static final double GROUNDED_ENDPOINT_MAX_DROP = 0.28D;
    private static final double VERTICAL_LEAD_MIN_SPEED = 0.16D;
    private static final double VERTICAL_LEAD_MIN_HEIGHT = 0.62D;
    private static final int ANCHOR_DEBUG_INTERVAL_TICKS = 20;
    private static final double FOLLOW_YAW_PROGRESS_PER_BLOCK = 0.125D;
    private static final double FOLLOW_YAW_MOVE_DEADBAND = 0.003D;
    private static final float FOLLOW_YAW_MAX_STEP = 8.0F;

    private static final Map<UUID, HoldHandData> ACTIVE = new ConcurrentHashMap<>();
    private static final Map<String, HoldAnchorState> ANCHORS = new ConcurrentHashMap<>();
    private static final Map<String, TeleportGuard> TELEPORT_GUARDS = new ConcurrentHashMap<>();
    private static final Map<String, Integer> RECOVERY = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> INPUT_ARRIVAL_TICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SNEAK_INPUT_TICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> INPUTS_THIS_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, InputSample> LATEST_INPUTS = new ConcurrentHashMap<>();
    private static final Map<String, ArrayDeque<HoldPairHistoryEntry>> PAIR_HISTORY = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SYNC_SEQUENCES = new ConcurrentHashMap<>();
    private static final Map<UUID, ReachabilityCache> REACHABILITY_CACHE = new ConcurrentHashMap<>();
    private static long lastServerTickNanos;
    private static double tickIntervalEmaMs = 50.0D;
    private static double currentConstraintScale = 1.0D;

    private HoldHandsManager() {
    }

    public static boolean isHoldingHands(ServerPlayer player) {
        return player != null && ACTIVE.containsKey(player.getUUID());
    }

    public static void togglePair(ServerPlayer initiator, ServerPlayer target) {
        if (initiator == null || target == null || initiator == target) {
            return;
        }

        HoldHandData initiatorData = ACTIVE.get(initiator.getUUID());
        if (initiatorData != null && target.getUUID().equals(initiatorData.partnerUuid())) {
            stopPair(initiator);
            initiator.displayClientMessage(Component.literal("已解除牵手"), true);
            target.displayClientMessage(Component.literal("已解除牵手"), true);
            return;
        }

        stopPair(initiator);
        stopPair(target);
        startPair(initiator, target);
        initiator.displayClientMessage(Component.literal("已与 " + target.getName().getString() + " 牵手"), true);
        target.displayClientMessage(Component.literal("已与 " + initiator.getName().getString() + " 牵手"), true);
    }

    private static void startPair(ServerPlayer initiator, ServerPlayer target) {
        float holdBodyYaw = initiator.getVisualRotationYInDegrees();
        double defaultDistance = Math.max(0.001D, HoldHandsLinkGeometry.horizontalDistance(initiator.position(), target.position()));
        HandPairChoice handChoice = chooseHandPair(initiator, target, defaultDistance);
        Vec3 sharedHandPoint = solveSharedHandPoint(initiator, target, defaultDistance,
                handChoice.activeSide(), handChoice.passiveSide());
        String key = pairKey(initiator.getUUID(), target.getUUID());
        TELEPORT_GUARDS.remove(key);
        RECOVERY.remove(key);
        PAIR_HISTORY.remove(key);
        LATEST_INPUTS.remove(initiator.getUUID());
        LATEST_INPUTS.remove(target.getUUID());
        INPUT_ARRIVAL_TICKS.remove(initiator.getUUID());
        INPUT_ARRIVAL_TICKS.remove(target.getUUID());
        INPUTS_THIS_TICK.remove(initiator.getUUID());
        INPUTS_THIS_TICK.remove(target.getUUID());
        REACHABILITY_CACHE.remove(initiator.getUUID());
        REACHABILITY_CACHE.remove(target.getUUID());
        Vec3 measuredCenter = initiator.position().add(target.position()).scale(0.5D);
        ANCHORS.put(key,
                new HoldAnchorState(sharedHandPoint, Vec3.ZERO, measuredCenter, Vec3.ZERO,
                        Vec3.ZERO, Vec3.ZERO, 0, 0, 0, 0, 0.0D,
                        defaultDistance, 0.0D, 0));
        ACTIVE.put(initiator.getUUID(), new HoldHandData(
                HoldHandsSkeletalPose.HoldRole.ACTIVE, handChoice.activeSide(), target.getUUID(),
                defaultDistance, holdBodyYaw, sharedHandPoint, initiator.position()));
        ACTIVE.put(target.getUUID(), new HoldHandData(
                HoldHandsSkeletalPose.HoldRole.PASSIVE, handChoice.passiveSide(), initiator.getUUID(),
                defaultDistance, holdBodyYaw, sharedHandPoint, initiator.position()));
        sync(initiator, true);
        sync(target, true);
    }

    private static HandPairChoice chooseHandPair(ServerPlayer initiator, ServerPlayer target,
                                                  double defaultDistance) {
        HandPairChoice left = scoreHandPair(initiator, target, defaultDistance,
                HoldHandsSkeletalPose.HandSide.LEFT, HoldHandsSkeletalPose.HandSide.RIGHT);
        HandPairChoice right = scoreHandPair(initiator, target, defaultDistance,
                HoldHandsSkeletalPose.HandSide.RIGHT, HoldHandsSkeletalPose.HandSide.LEFT);
        return right.score() + 0.06D < left.score() ? right : left;
    }

    private static HandPairChoice scoreHandPair(ServerPlayer initiator, ServerPlayer target,
                                                double defaultDistance,
                                                HoldHandsSkeletalPose.HandSide activeSide,
                                                HoldHandsSkeletalPose.HandSide passiveSide) {
        Vec3 point = solveSharedHandPoint(initiator, target, defaultDistance, activeSide, passiveSide);
        Vec3 activeShoulder = HoldHandsLinkGeometry.shoulderWorld(initiator.position(), initiator.getVisualRotationYInDegrees(), activeSide);
        Vec3 passiveShoulder = HoldHandsLinkGeometry.shoulderWorld(target.position(), initiator.getVisualRotationYInDegrees(), passiveSide);
        double activeReach = activeShoulder.distanceTo(point);
        double passiveReach = passiveShoulder.distanceTo(point);
        double overflow = Math.max(0.0D, activeReach - HoldHandsLinkGeometry.ARM_REACH)
                + Math.max(0.0D, passiveReach - HoldHandsLinkGeometry.ARM_REACH);
        double score = Math.max(activeReach, passiveReach) + Math.abs(activeReach - passiveReach) * 0.25D
                + overflow * 4.0D;
        if (!Double.isFinite(score)) {
            score = Double.MAX_VALUE;
        }
        return new HandPairChoice(activeSide, passiveSide, score);
    }

    private static void stopPair(ServerPlayer player) {
        stopPair(player, "manual_or_lifecycle");
    }

    private static void stopPair(ServerPlayer player, String reason) {
        if (player == null) {
            return;
        }

        HoldHandData data = ACTIVE.remove(player.getUUID());
        if (data != null) {
            LOGGER.info("[HoldHands] stop pair player={} partner={} reason={}",
                    player.getName().getString(), data.partnerUuid(), reason);
        }
        sync(player, false);
        if (data == null) {
            return;
        }

        ServerPlayer partner = getPlayer(player.getServer(), data.partnerUuid());
        if (partner != null) {
            String key = pairKey(player.getUUID(), partner.getUUID());
            ANCHORS.remove(key);
            TELEPORT_GUARDS.remove(key);
            RECOVERY.remove(key);
            PAIR_HISTORY.remove(key);
            REACHABILITY_CACHE.remove(player.getUUID());
            REACHABILITY_CACHE.remove(partner.getUUID());
            ACTIVE.remove(partner.getUUID());
            sync(partner, false);
        } else {
            String key = pairKey(player.getUUID(), data.partnerUuid());
            ANCHORS.remove(key);
            TELEPORT_GUARDS.remove(key);
            RECOVERY.remove(key);
            PAIR_HISTORY.remove(key);
            REACHABILITY_CACHE.remove(player.getUUID());
            REACHABILITY_CACHE.remove(data.partnerUuid());
        }
    }

    public static void cleanupForDisconnect(ServerPlayer player) {
        stopPair(player);
        if (player != null) {
            INPUT_ARRIVAL_TICKS.remove(player.getUUID());
            SNEAK_INPUT_TICKS.remove(player.getUUID());
            INPUTS_THIS_TICK.remove(player.getUUID());
            LATEST_INPUTS.remove(player.getUUID());
            REACHABILITY_CACHE.remove(player.getUUID());
        }
    }

    public static void tick(MinecraftServer server) {
        updateServerLoad(server);
        if (server == null || ACTIVE.isEmpty()) {
            return;
        }

        Set<UUID> processed = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (processed.contains(player.getUUID())) {
                continue;
            }

            HoldHandData data = ACTIVE.get(player.getUUID());
            if (data == null) {
                continue;
            }

            ServerPlayer partner = getPlayer(server, data.partnerUuid());
            if (!canKeepHolding(player, partner)) {
                stopPair(player, "partner_missing_dead_or_world_changed");
                continue;
            }

            HoldHandData partnerData = ACTIVE.get(partner.getUUID());
            if (partnerData == null) {
                stopPair(player, "partner_state_missing");
                continue;
            }

            ServerPlayer active = data.role() == HoldHandsSkeletalPose.HoldRole.ACTIVE ? player : partner;
            ServerPlayer passive = active == player ? partner : player;
            HoldHandData activeData = ACTIVE.get(active.getUUID());
            HoldHandData passiveData = ACTIVE.get(passive.getUUID());
            if (activeData == null || passiveData == null) {
                stopPair(player, "active_or_passive_state_missing");
                continue;
            }

            processed.add(active.getUUID());
            processed.add(passive.getUUID());

            String pairKey = pairKey(active.getUUID(), passive.getUUID());
            long worldTick = active.level().getGameTime();
            if (hasPendingTeleport(active) || hasPendingTeleport(passive)) {
                TeleportGuard guard = TELEPORT_GUARDS.get(pairKey);
                if (guard == null) {
                    // Another feature may own the vanilla pending teleport. Do not
                    // attach a hold-hands timeout to a teleport we did not create.
                    if (shouldSync(active)) {
                        sync(active, true);
                        sync(passive, true);
                    }
                    continue;
                } else if (worldTick - guard.sentTick() > TELEPORT_WAIT_TIMEOUT_TICKS
                        && worldTick - guard.lastWarningTick() > TELEPORT_WAIT_TIMEOUT_TICKS) {
                    LOGGER.warn("[HoldHands] pending teleport still unconfirmed for pair {}", pairKey);
                    TELEPORT_GUARDS.put(pairKey, guard.withLastWarningTick(worldTick));
                }
                if (shouldSync(active)) {
                    sync(active, true);
                    sync(passive, true);
                }
                continue;
            }

            if (TELEPORT_GUARDS.remove(pairKey) != null) {
                RECOVERY.put(pairKey, RECOVERY_TICKS);
            }

            Integer recoveryTicks = RECOVERY.get(pairKey);
            if (recoveryTicks != null && recoveryTicks > 0) {
                Vec3 recoveryPoint = solveSharedHandPoint(active, passive,
                        activeData.defaultDistance(), activeData.handSide(), passiveData.handSide());
                setPairSharedHandPoint(active, passive, recoveryPoint);
                recordPairHistory(pairKey, active, passive, recoveryPoint);
                RECOVERY.put(pairKey, recoveryTicks - 1);
                if (shouldSync(active)) {
                    sync(active, true);
                    sync(passive, true);
                }
                continue;
            }

            float holdBodyYaw = passiveData.holdBodyYaw();
            applyFollowerBodyYaw(passive, holdBodyYaw);
            Vec3 previousSharedHandPoint = activeData.sharedHandPoint() != null
                    ? activeData.sharedHandPoint()
                    : passiveData.sharedHandPoint();
            Vec3 sharedHandPoint = enforceAnchorRigidLink(active, passive, holdBodyYaw,
                    activeData.defaultDistance(), previousSharedHandPoint);
            setPairSharedHandPoint(active, passive, sharedHandPoint);
            if (shouldSync(active)) {
                sync(active, true);
                sync(passive, true);
            }
        }
    }

    /** Called from the vanilla input handler after the packet has reached the server thread. */
    public static void onInputReceived(ServerPlayer player, Input input) {
        if (player != null && input != null && player.level() != null) {
            INPUT_ARRIVAL_TICKS.put(player.getUUID(), player.level().getGameTime());
            if (input.shift()) {
                SNEAK_INPUT_TICKS.put(player.getUUID(), player.level().getGameTime());
            } else {
                SNEAK_INPUT_TICKS.remove(player.getUUID());
            }
        }
    }

    public static boolean hasRecentSneakInput(ServerPlayer player) {
        if (player == null || player.level() == null) {
            return false;
        }
        Long tick = SNEAK_INPUT_TICKS.get(player.getUUID());
        return tick != null && player.level().getGameTime() - tick <= 5L;
    }

    public static void onInputPacketReceived(ServerPlayer player, HoldHandsInputC2SPacket packet) {
        if (player == null || packet == null || !isHoldingHands(player)
                || packet.sequence() < 0 || !Float.isFinite(packet.yaw())) {
            return;
        }
        InputSample previous = LATEST_INPUTS.get(player.getUUID());
        if (previous != null && packet.sequence() <= previous.sequence()) {
            return;
        }
        if (previous != null && packet.sequence() - previous.sequence() > MAX_INPUT_SEQUENCE_JUMP) {
            return;
        }
        long serverTick = player.level().getGameTime();
        if (packet.clientTick() < 0L || Math.abs(packet.clientTick() - serverTick) > 1200L) {
            return;
        }
        Long lastArrival = INPUT_ARRIVAL_TICKS.get(player.getUUID());
        int count = lastArrival != null && lastArrival == serverTick
                ? INPUTS_THIS_TICK.getOrDefault(player.getUUID(), 0) : 0;
        if (count >= 3) {
            return;
        }
        Input input = new Input(packet.forward(), packet.backward(), packet.left(), packet.right(),
                packet.jump(), packet.sneak(), packet.sprint());
        LATEST_INPUTS.put(player.getUUID(), new InputSample(packet.sequence(), serverTick,
                Mth.wrapDegrees(packet.yaw()), input));
        INPUT_ARRIVAL_TICKS.put(player.getUUID(), serverTick);
        INPUTS_THIS_TICK.put(player.getUUID(), count + 1);
    }

    public static void syncAllTo(ServerPlayer receiver) {
        MinecraftServer server = receiver.getServer();
        if (server == null) {
            return;
        }

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            HoldHandData data = ACTIVE.get(player.getUUID());
            if (data != null) {
                ServerPlayNetworking.send(receiver, createPacket(server, player, true, data));
            }
        }
    }

    private static void sync(ServerPlayer player, boolean active) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }

        HoldHandData data = ACTIVE.get(player.getUUID());
        HoldHandsSyncS2CPacket packet = createPacket(server, player, active, data);
        for (ServerPlayer receiver : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(receiver, packet);
        }
    }

    private static HoldHandsSyncS2CPacket createPacket(MinecraftServer server, ServerPlayer player,
                                                       boolean active, HoldHandData data) {
        int side = data != null && data.handSide() == HoldHandsSkeletalPose.HandSide.LEFT
                ? HoldHandsSyncS2CPacket.HAND_LEFT
                : HoldHandsSyncS2CPacket.HAND_RIGHT;
        int role = data != null && data.role() == HoldHandsSkeletalPose.HoldRole.PASSIVE
                ? HoldHandsSyncS2CPacket.ROLE_PASSIVE : HoldHandsSyncS2CPacket.ROLE_ACTIVE;
        ServerPlayer partner = data != null ? getPlayer(server, data.partnerUuid()) : null;
        int partnerId = partner != null ? partner.getId() : HoldHandsSyncS2CPacket.NO_PARTNER;
        float defaultDistance = data != null && Double.isFinite(data.defaultDistance())
                ? (float) Mth.clamp(data.defaultDistance(), HoldHandsLinkGeometry.MIN_BODY_DISTANCE,
                HoldHandsLinkGeometry.NATURAL_MAX_SHOULDER_DISTANCE) : 0.0F;
        float holdBodyYaw = data != null && Float.isFinite(data.holdBodyYaw())
                ? Mth.wrapDegrees(data.holdBodyYaw()) : 0.0F;
        Vec3 sharedHandPoint = data != null && finiteVec(data.sharedHandPoint()) ? data.sharedHandPoint() : Vec3.ZERO;
        long sequence = SYNC_SEQUENCES.merge(player.getUUID(), 1L, Long::sum);
        HoldAnchorState anchor = data != null && partner != null
                ? ANCHORS.get(pairKey(player.getUUID(), partner.getUUID())) : null;
        Vec3 velocity = anchor != null && finiteVec(anchor.centerVelocity())
                ? HoldHandsLinkGeometry.clampSpeed(anchor.centerVelocity(), 4.0D)
                : finiteVec(player.getDeltaMovement()) ? HoldHandsLinkGeometry.clampSpeed(player.getDeltaMovement(), 4.0D) : Vec3.ZERO;
        float tension = anchor == null ? 0.0F : (float) Mth.clamp(anchor.tension(), 0.0D, 1.0D);
        float relativeDistance = anchor == null ? defaultDistance : (float) Mth.clamp(anchor.relativeDistance(), 0.0D, 8.0D);
        float relativeSpeed = anchor == null ? 0.0F : (float) Mth.clamp(anchor.relativeSpeed(), 0.0D, 8.0D);
        return new HoldHandsSyncS2CPacket(player.getId(), active, sequence, role, side, partnerId, defaultDistance, holdBodyYaw,
                (float) sharedHandPoint.x, (float) sharedHandPoint.y, (float) sharedHandPoint.z,
                player.level().getGameTime(), (float) velocity.x, (float) velocity.y, (float) velocity.z,
                tension, relativeDistance, relativeSpeed);
    }

    private static boolean shouldSync(ServerPlayer player) {
        return player != null && player.level().getGameTime() % SYNC_INTERVAL_TICKS == 0L;
    }

    private static boolean hasPendingTeleport(ServerPlayer player) {
        return player != null && player.connection instanceof ServerPlayNetworkHandlerAccessor accessor
                && accessor.monvhua$getRequestedTeleportPos() != null;
    }

    private static void updateServerLoad(MinecraftServer server) {
        long now = System.nanoTime();
        if (lastServerTickNanos == 0L) {
            lastServerTickNanos = now;
            tickIntervalEmaMs = 50.0D;
            currentConstraintScale = 1.0D;
            return;
        }
        double intervalMs = (now - lastServerTickNanos) / 1_000_000.0D;
        lastServerTickNanos = now;
        if (!Double.isFinite(intervalMs)) {
            intervalMs = 50.0D;
        }
        intervalMs = Mth.clamp(intervalMs, 1.0D, 1000.0D);
        tickIntervalEmaMs = tickIntervalEmaMs * 0.9D + intervalMs * 0.1D;
        currentConstraintScale = tickIntervalEmaMs <= 60.0D ? 1.0D
                : tickIntervalEmaMs >= 200.0D ? 0.25D
                : Mth.clamp(1.0D - (tickIntervalEmaMs - 60.0D) / 140.0D * 0.75D, 0.25D, 1.0D);
    }

    private static double constraintScale() {
        return currentConstraintScale;
    }

    private static ServerPlayer getPlayer(MinecraftServer server, UUID uuid) {
        return server != null && uuid != null ? server.getPlayerList().getPlayer(uuid) : null;
    }

    private static boolean canKeepHolding(ServerPlayer follower, ServerPlayer leader) {
        return follower != null
                && leader != null
                && follower.isAlive()
                && leader.isAlive()
                && follower.level() == leader.level();
    }

    private static float updateHoldBodyYaw(ServerPlayer leader, ServerPlayer follower,
                                           HoldHandData followerData, double pullDistance) {
        float currentYaw = followerData == null ? follower.getVisualRotationYInDegrees() : followerData.holdBodyYaw();
        float targetYaw = leader.getVisualRotationYInDegrees();
        float nextYaw = currentYaw;
        float delta = Mth.wrapDegrees(targetYaw - currentYaw);
        if (Math.abs(delta) <= 1.25F) {
            nextYaw = Mth.wrapDegrees(targetYaw);
        } else if (pullDistance > FOLLOW_YAW_MOVE_DEADBAND) {
            double progress = Mth.clamp(pullDistance * FOLLOW_YAW_PROGRESS_PER_BLOCK, 0.0D, 1.0D);
            float maxStep = (float) Math.min(FOLLOW_YAW_MAX_STEP, Math.max(0.0D,
                    Math.abs(delta) * progress));
            nextYaw = stepTowardsAngle(currentYaw, targetYaw, maxStep);
        }

        setPairHoldBodyYaw(leader, follower, nextYaw, leader.position());
        return nextYaw;
    }

    private static void setPairHoldBodyYaw(ServerPlayer leader, ServerPlayer follower, float holdBodyYaw) {
        setPairHoldBodyYaw(leader, follower, holdBodyYaw, leader.position());
    }

    private static void setPairHoldBodyYaw(ServerPlayer leader, ServerPlayer follower,
                                           float holdBodyYaw, Vec3 lastLeaderPos) {
        HoldHandData leaderData = ACTIVE.get(leader.getUUID());
        if (leaderData != null) {
            ACTIVE.put(leader.getUUID(), leaderData.withHoldBodyYaw(holdBodyYaw, lastLeaderPos));
        }
        HoldHandData followerData = ACTIVE.get(follower.getUUID());
        if (followerData != null) {
            ACTIVE.put(follower.getUUID(), followerData.withHoldBodyYaw(holdBodyYaw, lastLeaderPos));
        }
    }

    private static void applyFollowerBodyYaw(ServerPlayer follower, float holdBodyYaw) {
        float yaw = Mth.wrapDegrees(holdBodyYaw);
        follower.setYBodyRot(yaw);
    }

    private static void setPairSharedHandPoint(ServerPlayer leader, ServerPlayer follower, Vec3 sharedHandPoint) {
        HoldHandData leaderData = ACTIVE.get(leader.getUUID());
        HoldHandData followerData = ACTIVE.get(follower.getUUID());
        Vec3 stabilized = finiteVec(sharedHandPoint) ? clampWorldPosition(sharedHandPoint) : Vec3.ZERO;
        if (leaderData != null) {
            ACTIVE.put(leader.getUUID(), leaderData.withSharedHandPoint(stabilized));
        }
        if (followerData != null) {
            ACTIVE.put(follower.getUUID(), followerData.withSharedHandPoint(stabilized));
        }
    }

    private static boolean finiteVec(Vec3 value) {
        return value != null && Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }

    private static Vec3 stabilizeSharedHandPoint(Vec3 previous, Vec3 target,
                                                  ServerPlayer leader, ServerPlayer follower) {
        if (target == null) {
            return Vec3.ZERO;
        }
        if (previous == null || previous.lengthSqr() <= 0.000001D) {
            return target;
        }

        boolean airborne = (leader != null && (!leader.onGround() || leader.getAbilities().flying))
                || (follower != null && (!follower.onGround() || follower.getAbilities().flying));
        if (!airborne && Math.abs(target.y - previous.y) < SHARED_POINT_GROUNDED_Y_DEADBAND) {
            target = new Vec3(target.x, previous.y, target.z);
        }

        double distance = previous.distanceTo(target);
        if (distance < SHARED_POINT_DEADBAND) {
            return previous;
        }

        double distanceT = smoothUnit((distance - SHARED_POINT_DEADBAND)
                / Math.max(0.000001D, SHARED_POINT_FAST_DISTANCE - SHARED_POINT_DEADBAND));
        double speedT = smoothUnit((averageSpeed(leader, follower) - 0.08D) / 0.42D);
        double baseAlpha = airborne ? SHARED_POINT_AIRBORNE_ALPHA : SHARED_POINT_GROUNDED_ALPHA;
        double maxAlpha = airborne ? 0.78D : 0.42D;
        double alpha = baseAlpha + (maxAlpha - baseAlpha) * Math.max(distanceT, speedT * 0.85D);
        if (distance >= 1.20D) {
            alpha = 1.0D;
        }
        return previous.lerp(target, alpha);
    }

    private static double averageSpeed(ServerPlayer leader, ServerPlayer follower) {
        Vec3 leaderVelocity = leader == null ? Vec3.ZERO : leader.getDeltaMovement();
        Vec3 followerVelocity = follower == null ? Vec3.ZERO : follower.getDeltaMovement();
        return leaderVelocity.add(followerVelocity).scale(0.5D).length();
    }

    private static Vec3 enforceAnchorRigidLink(ServerPlayer leader, ServerPlayer follower,
                                                float holdBodyYaw, double defaultDistance,
                                                Vec3 previousSharedHandPoint) {
        float leaderBodyYaw = leader.getVisualRotationYInDegrees();
        float followerBodyYaw = holdBodyYaw;
        String key = pairKey(leader.getUUID(), follower.getUUID());
        HoldAnchorState state = ANCHORS.get(key);
        HoldHandData leaderData = ACTIVE.get(leader.getUUID());
        HoldHandData followerData = ACTIVE.get(follower.getUUID());
        HoldHandsSkeletalPose.HandSide leaderSide = leaderData == null
                ? HoldHandsSkeletalPose.ACTIVE_ROLE_HAND : leaderData.handSide();
        HoldHandsSkeletalPose.HandSide followerSide = followerData == null
                ? HoldHandsSkeletalPose.PASSIVE_ROLE_HAND : followerData.handSide();
        Vec3 measuredCenter = leader.position().add(follower.position()).scale(0.5D);
        if (state == null || state.center() == null || state.position() == null) {
            Vec3 start = previousSharedHandPoint != null && previousSharedHandPoint.lengthSqr() > 0.000001D
                    ? previousSharedHandPoint
                    : solveSharedHandPoint(leader, follower, defaultDistance, leaderSide, followerSide);
            state = new HoldAnchorState(start, Vec3.ZERO, measuredCenter, Vec3.ZERO,
                    Vec3.ZERO, Vec3.ZERO, 0, 0, 0, 0, 0.0D,
                    defaultDistance, 0.0D, 0);
        }

        int bootstrapTicks = Math.min(BOOTSTRAP_TICKS, state.bootstrapTicks() + 1);
        boolean bootstrap = state.bootstrapTicks() < BOOTSTRAP_TICKS;

        String rawVerticalLeadReason = verticalLeadReason(leader, follower);
        boolean verticalCandidate = !"none".equals(rawVerticalLeadReason);
        int verticalTicks = verticalCandidate
                ? Math.min(PAIR_VERTICAL_CONFIRM_TICKS, state.verticalTicks() + 1)
                : state.verticalTicks();
        int verticalReleaseTicks = verticalCandidate
                ? 0
                : Math.min(PAIR_VERTICAL_RELEASE_TICKS, state.verticalReleaseTicks() + 1);
        boolean useVerticalLead = verticalTicks >= PAIR_VERTICAL_CONFIRM_TICKS
                && verticalReleaseTicks < PAIR_VERTICAL_RELEASE_TICKS;
        if (!useVerticalLead && verticalReleaseTicks >= PAIR_VERTICAL_RELEASE_TICKS) {
            verticalTicks = 0;
        }
        String verticalLeadReason = useVerticalLead ? rawVerticalLeadReason
                : verticalCandidate ? "pending:" + rawVerticalLeadReason : "none";

        Vec3 leaderIntent = filterPairIntent(state.leaderIntent(), inputIntentVelocity(leader), useVerticalLead, bootstrap);
        Vec3 followerIntent = filterPairIntent(state.followerIntent(), inputIntentVelocity(follower), useVerticalLead, bootstrap);
        Vec3 pairVelocity = pairIntentVelocity(leaderIntent, followerIntent, useVerticalLead);
        PairCenterResult centerResult = updatePairCenter(state, measuredCenter, pairVelocity, useVerticalLead, bootstrap);
        Vec3 center = centerResult.center();
        Vec3 centerVelocity = centerResult.velocity();

        Vec3 pairOffset = desiredPairOffsetForAnchor(holdBodyYaw, defaultDistance, leader, follower,
                useVerticalLead, leaderSide);
        Vec3 leaderTarget = center.subtract(pairOffset.scale(0.5D));
        Vec3 followerTarget = center.add(pairOffset.scale(0.5D));
        if (!useVerticalLead) {
            leaderTarget = new Vec3(leaderTarget.x, leader.getY(), leaderTarget.z);
            followerTarget = new Vec3(followerTarget.x, follower.getY(), followerTarget.z);
        }
        leaderTarget = resolveReachableFeet(leader, leaderTarget);
        followerTarget = resolveReachableFeet(follower, followerTarget);

        int teleportTicks = constraintScale() < 0.5D
                ? 0
                : needsPairTeleport(leader, follower, leaderTarget, followerTarget)
                ? state.teleportTicks() + 1 : 0;
        Vec3 leaderCorrection;
        Vec3 followerCorrection;
        Vec3 actualOffset = follower.position().subtract(leader.position());
        Vec3 relativeVelocity = follower.getDeltaMovement().subtract(leader.getDeltaMovement());
        if (teleportTicks >= PAIR_TELEPORT_CONFIRM_TICKS) {
            TELEPORT_GUARDS.put(key, new TeleportGuard(leader.level().getGameTime(), leaderTarget, followerTarget));
            leader.teleportTo(leaderTarget.x, leaderTarget.y, leaderTarget.z);
            follower.teleportTo(followerTarget.x, followerTarget.y, followerTarget.z);
            applyBoundedVelocityImpulse(leader, centerVelocity, 0.35D);
            applyBoundedVelocityImpulse(follower, centerVelocity, 0.35D);
            leaderCorrection = leaderTarget.subtract(leader.position());
            followerCorrection = followerTarget.subtract(follower.position());
            teleportTicks = 0;
        } else {
            Vec3 relativeInput = followerIntent.subtract(leaderIntent).scale(RELATIVE_INPUT_GAIN);
            Vec3 relativeCorrection = solveSpringCorrection(actualOffset, pairOffset, relativeVelocity,
                    relativeInput, useVerticalLead);
            leaderCorrection = applyPairSpringCorrection(leader, centerVelocity, relativeCorrection,
                    false, useVerticalLead, bootstrap);
            followerCorrection = applyPairSpringCorrection(follower, centerVelocity, relativeCorrection,
                    true, useVerticalLead, bootstrap);
        }

        double followerPullDistance = Math.max(horizontalDistance(follower.position(), followerTarget),
                horizontalDistance(Vec3.ZERO, centerVelocity));
        followerBodyYaw = updateHoldBodyYaw(leader, follower, followerData, followerPullDistance);
        applyFollowerBodyYaw(follower, followerBodyYaw);

        Vec3 desiredEndpoint = solveSharedHandPoint(leaderTarget, followerTarget,
                endpointMotion(leaderIntent, useVerticalLead),
                endpointMotion(followerIntent, useVerticalLead),
                leaderBodyYaw, followerBodyYaw, defaultDistance, previousSharedHandPoint,
                leaderSide, followerSide);
        Vec3 anchorPosition = stabilizeAnchorEndpoint(state.position(), desiredEndpoint, useVerticalLead);
        Vec3 anchorVelocity = state.position() == null ? Vec3.ZERO : anchorPosition.subtract(state.position());
        actualOffset = follower.position().subtract(leader.position());
        relativeVelocity = follower.getDeltaMovement().subtract(leader.getDeltaMovement());
        double relativeDistance = finiteVec(actualOffset)
                ? actualOffset.length() : defaultDistance;
        double relativeSpeed = finiteVec(relativeVelocity)
                ? Math.min(MAX_RELATIVE_SPEED, relativeVelocity.length()) : 0.0D;
        double stretch = Math.max(0.0D, relativeDistance - Math.max(0.001D, defaultDistance));
        double tension = Mth.clamp(stretch / MAX_STRETCH + relativeSpeed * TENSION_SPEED_WEIGHT, 0.0D, 1.0D);
        boolean noPairInput = new Vec3(leaderIntent.x, 0.0D, leaderIntent.z).lengthSqr()
                + new Vec3(followerIntent.x, 0.0D, followerIntent.z).lengthSqr() <= 0.0004D;
        Vec3 settleError = actualOffset.subtract(pairOffset);
        if (!useVerticalLead) {
            settleError = new Vec3(settleError.x, 0.0D, settleError.z);
        }
        boolean settled = noPairInput
                && new Vec3(centerVelocity.x, 0.0D, centerVelocity.z).length() <= SETTLE_SPEED_EPSILON
                && relativeSpeed <= SETTLE_SPEED_EPSILON
                && settleError.length() <= SETTLE_POSITION_EPSILON;
        if (settled) {
            zeroHorizontalVelocity(leader);
            zeroHorizontalVelocity(follower);
            center = measuredCenter;
            centerVelocity = Vec3.ZERO;
        }
        int strainTicks = tension >= 0.85D ? Math.min(STRAIN_CONFIRM_TICKS, state.strainTicks() + 1)
                : Math.max(0, state.strainTicks() - 2);
        ANCHORS.put(key, new HoldAnchorState(anchorPosition, anchorVelocity, center, centerVelocity,
                leaderIntent, followerIntent, verticalTicks, verticalReleaseTicks, teleportTicks, bootstrapTicks, tension,
                relativeDistance, relativeSpeed, strainTicks));
        recordPairHistory(key, leader, follower, anchorPosition);

        logAnchorDebug(key, leader, follower, anchorPosition, centerVelocity, desiredEndpoint,
                leaderTarget, followerTarget, leaderIntent, followerIntent, useVerticalLead,
                verticalLeadReason, leaderCorrection, followerCorrection,
                relativeDistance, relativeSpeed, tension, settled);
        if (useVerticalLead) {
            leader.fallDistance = Math.min(leader.fallDistance, follower.fallDistance);
            follower.fallDistance = Math.min(follower.fallDistance, leader.fallDistance);
        }

        return anchorPosition;
    }

    private static void zeroHorizontalVelocity(ServerPlayer player) {
        if (player == null || !finiteVec(player.getDeltaMovement())) {
            return;
        }
        Vec3 velocity = player.getDeltaMovement();
        if (Math.abs(velocity.x) > 0.0001D || Math.abs(velocity.z) > 0.0001D) {
            player.setDeltaMovement(0.0D, velocity.y, 0.0D);
            player.hurtMarked = true;
        }
    }

    private static Vec3 filterPairIntent(Vec3 previous, Vec3 raw, boolean useVerticalLead, boolean bootstrap) {
        Vec3 previousIntent = previous == null ? Vec3.ZERO : previous;
        Vec3 target = raw == null ? Vec3.ZERO : raw;
        if (!useVerticalLead) {
            previousIntent = new Vec3(previousIntent.x, 0.0D, previousIntent.z);
            target = new Vec3(target.x, 0.0D, target.z);
        }
        double alpha = bootstrap ? BOOTSTRAP_INTENT_ALPHA : NORMAL_INTENT_ALPHA;
        return previousIntent.lerp(target, alpha);
    }

    private static Vec3 pairIntentVelocity(Vec3 leaderIntent, Vec3 followerIntent, boolean useVerticalLead) {
        Vec3 combined = (leaderIntent == null ? Vec3.ZERO : leaderIntent)
                .add(followerIntent == null ? Vec3.ZERO : followerIntent)
                .scale(0.5D);
        Vec3 horizontal = HoldHandsLinkGeometry.clampSpeed(new Vec3(combined.x, 0.0D, combined.z),
                PAIR_MAX_HORIZONTAL_SPEED);
        double y = useVerticalLead ? Mth.clamp(combined.y, -PAIR_MAX_VERTICAL_SPEED, PAIR_MAX_VERTICAL_SPEED) : 0.0D;
        return new Vec3(horizontal.x, y, horizontal.z);
    }

    private static PairCenterResult updatePairCenter(HoldAnchorState state, Vec3 measuredCenter,
                                                     Vec3 pairVelocity, boolean useVerticalLead,
                                                     boolean bootstrap) {
        Vec3 center = state.center() == null ? measuredCenter : state.center();
        Vec3 previousVelocity = state.centerVelocity() == null ? Vec3.ZERO : state.centerVelocity();
        Vec3 measuredError = measuredCenter.subtract(center);
        Vec3 measuredCorrection = HoldHandsLinkGeometry.clampSpeed(
                new Vec3(measuredError.x, 0.0D, measuredError.z)
                        .scale(PAIR_CENTER_STIFFNESS * constraintScale()),
                PAIR_CENTER_MAX_MEASURED_CORRECTION);
        double yCorrection = 0.0D;
        if (useVerticalLead) {
            yCorrection = Mth.clamp(measuredError.y * PAIR_CENTER_STIFFNESS * constraintScale(),
                    -PAIR_CENTER_MAX_MEASURED_CORRECTION, PAIR_CENTER_MAX_MEASURED_CORRECTION);
        }

        Vec3 targetVelocity = clampPairVelocity(pairVelocity.add(measuredCorrection).add(0.0D, yCorrection, 0.0D),
                useVerticalLead, bootstrap);
        double maxAcceleration = bootstrap ? BOOTSTRAP_MAX_ACCELERATION : NORMAL_MAX_ACCELERATION;
        Vec3 velocityDelta = HoldHandsLinkGeometry.clampSpeed(targetVelocity.subtract(previousVelocity),
                maxAcceleration * constraintScale());
        Vec3 nextVelocity = clampPairVelocity(previousVelocity.add(velocityDelta), useVerticalLead, bootstrap);
        if (pairVelocity.lengthSqr() <= CENTER_VELOCITY_DEADBAND * CENTER_VELOCITY_DEADBAND
                && measuredError.lengthSqr() <= 0.02D * 0.02D
                && nextVelocity.lengthSqr() <= CENTER_VELOCITY_DEADBAND * CENTER_VELOCITY_DEADBAND) {
            nextVelocity = Vec3.ZERO;
        }
        Vec3 nextCenter = center.add(nextVelocity);
        if (!useVerticalLead) {
            nextVelocity = new Vec3(nextVelocity.x, 0.0D, nextVelocity.z);
            nextCenter = new Vec3(nextCenter.x, measuredCenter.y, nextCenter.z);
        }
        return new PairCenterResult(nextCenter, nextVelocity);
    }

    private static Vec3 desiredPairOffsetForAnchor(float holdBodyYaw, double defaultDistance,
                                                    ServerPlayer leader, ServerPlayer follower,
                                                    boolean useVerticalLead,
                                                    HoldHandsSkeletalPose.HandSide leaderSide) {
        Vec3 base = HoldHandsLinkGeometry.defaultFollowerOffset(holdBodyYaw, leaderSide);
        Vec3 horizontal = new Vec3(base.x, 0.0D, base.z);
        if (horizontal.lengthSqr() <= 0.000001D) {
            horizontal = new Vec3(1.0D, 0.0D, 0.0D);
        }
        double distance = Mth.clamp(defaultDistance,
                HoldHandsLinkGeometry.MIN_BODY_DISTANCE, HoldHandsLinkGeometry.NATURAL_MAX_SHOULDER_DISTANCE);
        double y = useVerticalLead ? Mth.clamp(follower.getY() - leader.getY(),
                -HoldHandsLinkGeometry.ARM_REACH, HoldHandsLinkGeometry.ARM_REACH) : 0.0D;
        Vec3 direction = horizontal.normalize();
        return new Vec3(direction.x * distance, y, direction.z * distance);
    }

    private static boolean needsPairTeleport(ServerPlayer leader, ServerPlayer follower,
                                             Vec3 leaderTarget, Vec3 followerTarget) {
        return leader.position().distanceTo(leaderTarget) >= PAIR_TELEPORT_DISTANCE
                || follower.position().distanceTo(followerTarget) >= PAIR_TELEPORT_DISTANCE;
    }

    private static Vec3 solveSpringCorrection(Vec3 actualOffset, Vec3 desiredOffset,
                                                Vec3 relativeVelocity, Vec3 relativeInput,
                                                boolean useVerticalLead) {
        if (!finiteVec(actualOffset) || !finiteVec(desiredOffset) || !finiteVec(relativeVelocity)) {
            return Vec3.ZERO;
        }
        Vec3 error = actualOffset.subtract(desiredOffset);
        if (error.lengthSqr() <= RELATIVE_POSITION_DEADBAND * RELATIVE_POSITION_DEADBAND) {
            error = Vec3.ZERO;
        }
        if (!useVerticalLead) {
            error = new Vec3(error.x, 0.0D, error.z);
            relativeVelocity = new Vec3(relativeVelocity.x, 0.0D, relativeVelocity.z);
        }
        if (relativeVelocity.lengthSqr() <= RELATIVE_SPEED_DEADBAND * RELATIVE_SPEED_DEADBAND) {
            relativeVelocity = Vec3.ZERO;
        }
        Vec3 correction = error.scale(-SPRING_STIFFNESS)
                .add(relativeVelocity.scale(-SPRING_DAMPING));
        if (finiteVec(relativeInput)) {
            correction = correction.add(relativeInput);
        }
        if (correction.lengthSqr() <= 0.0001D) {
            return Vec3.ZERO;
        }
        return HoldHandsLinkGeometry.clampSpeed(correction, MAX_RELATIVE_CORRECTION);
    }

    private static Vec3 applyPairSpringCorrection(ServerPlayer player, Vec3 centerVelocity,
                                                   Vec3 relativeCorrection, boolean follower,
                                                   boolean useVerticalLead, boolean bootstrap) {
        if (player == null || !finiteVec(centerVelocity) || !finiteVec(relativeCorrection)) {
            return Vec3.ZERO;
        }
        Vec3 desired = centerVelocity.add(relativeCorrection.scale(follower ? 0.5D : -0.5D));
        Vec3 current = player.getDeltaMovement();
        if (!finiteVec(current)) {
            current = Vec3.ZERO;
        }
        Vec3 impulse = desired.subtract(current).scale(0.42D * constraintScale());
        if (!useVerticalLead) {
            impulse = new Vec3(impulse.x, 0.0D, impulse.z);
        }
        double maxImpulse = bootstrap ? BOOTSTRAP_MAX_IMPULSE : NORMAL_MAX_IMPULSE;
        Vec3 horizontal = HoldHandsLinkGeometry.clampSpeed(new Vec3(impulse.x, 0.0D, impulse.z), maxImpulse);
        double vertical = useVerticalLead
                ? Mth.clamp(impulse.y, -maxImpulse * 0.5D, maxImpulse * 0.5D) : 0.0D;
        Vec3 bounded = new Vec3(horizontal.x, vertical, horizontal.z);
        Vec3 nextVelocity = current.add(bounded);
        if (finiteVec(nextVelocity)) {
            nextVelocity = HoldHandsLinkGeometry.clampSpeed(nextVelocity, 3.5D);
            player.setDeltaMovement(nextVelocity);
            player.hurtMarked = true;
        }
        return bounded;
    }

    private static Vec3 applyPairPlayerCorrection(ServerPlayer player, Vec3 targetFeet,
                                                   Vec3 centerVelocity, boolean useVerticalLead) {
        Vec3 delta = targetFeet.subtract(player.position());
        Vec3 horizontalDelta = new Vec3(delta.x, 0.0D, delta.z);
        Vec3 correction = Vec3.ZERO;
        if (horizontalDelta.length() > PAIR_POSITION_DEADBAND) {
            correction = HoldHandsLinkGeometry.clampSpeed(horizontalDelta.scale(PAIR_POSITION_STIFFNESS),
                    PAIR_MAX_CORRECTION_SPEED);
        }
        Vec3 current = player.getDeltaMovement();
        Vec3 currentHorizontal = new Vec3(current.x, 0.0D, current.z);
        Vec3 desiredHorizontal = new Vec3(centerVelocity.x, 0.0D, centerVelocity.z);
        Vec3 centerImpulse = desiredHorizontal.subtract(currentHorizontal).scale(0.35D * constraintScale());
        Vec3 impulse = centerImpulse.add(correction.scale(constraintScale()));
        double verticalImpulse = 0.0D;
        if (useVerticalLead) {
            double correctionY = Mth.clamp(delta.y * PAIR_VERTICAL_STIFFNESS,
                    -PAIR_MAX_VERTICAL_CORRECTION_SPEED, PAIR_MAX_VERTICAL_CORRECTION_SPEED);
            verticalImpulse = Mth.clamp((centerVelocity.y - current.y) * 0.25D
                            + correctionY * constraintScale(),
                    -PAIR_MAX_VERTICAL_CORRECTION_SPEED, PAIR_MAX_VERTICAL_CORRECTION_SPEED);
        }
        impulse = HoldHandsLinkGeometry.clampSpeed(new Vec3(impulse.x, 0.0D, impulse.z), 0.45D);
        Vec3 nextVelocity = current.add(new Vec3(impulse.x, verticalImpulse, impulse.z));
        if (nextVelocity.distanceToSqr(current) > 0.000001D) {
            player.setDeltaMovement(nextVelocity);
            player.hurtMarked = true;
        }
        return impulse.add(0.0D, verticalImpulse, 0.0D);
    }

    private static Vec3 clampPairVelocity(Vec3 velocity, boolean useVerticalLead, boolean bootstrap) {
        Vec3 horizontal = HoldHandsLinkGeometry.clampSpeed(
                new Vec3(velocity.x, 0.0D, velocity.z).scale(constraintScale()),
                bootstrap ? BOOTSTRAP_MAX_CENTER_SPEED : NORMAL_MAX_CENTER_SPEED);
        double y = useVerticalLead
                ? Mth.clamp(velocity.y, -PAIR_MAX_VERTICAL_SPEED, PAIR_MAX_VERTICAL_SPEED)
                : 0.0D;
        return new Vec3(horizontal.x, y, horizontal.z);
    }

    private static Vec3 stabilizeAnchorEndpoint(Vec3 previous, Vec3 target, boolean useVerticalLead) {
        if (target == null) {
            return previous == null ? Vec3.ZERO : previous;
        }
        if (previous == null || previous.lengthSqr() <= 0.000001D) {
            return target;
        }
        double distance = previous.distanceTo(target);
        if (distance <= SHARED_POINT_DEADBAND) {
            return previous;
        }
        if (distance >= 1.20D) {
            return target;
        }
        double alpha = useVerticalLead ? 0.58D : 0.34D;
        return previous.lerp(target, alpha);
    }

    private static Vec3 inputIntentVelocity(ServerPlayer player) {
        if (player == null) {
            return Vec3.ZERO;
        }

        InputSample sample = LATEST_INPUTS.get(player.getUUID());
        double freshness = inputFreshness(player, sample);
        Input input = sample != null && freshness > 0.0D
                ? sample.input() : player.getLastClientInput();
        double forwardAmount = (input.forward() ? 1.0D : 0.0D) - (input.backward() ? 1.0D : 0.0D);
        double sideAmount = (input.right() ? 1.0D : 0.0D) - (input.left() ? 1.0D : 0.0D);
        Vec3 horizontal = Vec3.ZERO;
        if (forwardAmount != 0.0D || sideAmount != 0.0D) {
            double yaw = Math.toRadians(sample != null && freshness > 0.0D
                    ? sample.yaw() : player.getYRot());
            Vec3 forward = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
            Vec3 right = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw));
            horizontal = forward.scale(forwardAmount).add(right.scale(sideAmount));
            if (horizontal.lengthSqr() > 1.0D) {
                horizontal = horizontal.normalize();
            }
            horizontal = horizontal.scale(input.shift()
                    ? ANCHOR_SNEAK_INPUT_SPEED
                    : input.sprint() ? ANCHOR_SPRINT_INPUT_SPEED : ANCHOR_WALK_INPUT_SPEED);
        }

        double vertical = 0.0D;
        if (player.getAbilities().flying) {
            vertical += input.jump() ? ANCHOR_FLY_VERTICAL_INPUT_SPEED : 0.0D;
            vertical -= input.shift() ? ANCHOR_FLY_VERTICAL_INPUT_SPEED : 0.0D;
        } else if (input.jump() && player.onGround()) {
            vertical = ANCHOR_JUMP_INPUT_SPEED;
        }

        return new Vec3(horizontal.x, vertical, horizontal.z).scale(freshness);
    }

    /** Resolves a server-authoritative target without moving a player through solid blocks. */
    private static Vec3 resolveReachableFeet(ServerPlayer player, Vec3 desired) {
        if (player == null || desired == null || !Double.isFinite(desired.x)
                || !Double.isFinite(desired.y) || !Double.isFinite(desired.z)) {
            return player == null ? Vec3.ZERO : player.position();
        }
        desired = clampWorldPosition(desired);
        Vec3 current = player.position();
        long tick = player.level().getGameTime();
        if (isSafeFeetPosition(player, desired) && isClearPath(player, current, desired)) {
            REACHABILITY_CACHE.put(player.getUUID(), new ReachabilityCache(tick, desired, desired));
            return desired;
        }
        ReachabilityCache cached = REACHABILITY_CACHE.get(player.getUUID());
        if (cached != null && tick - cached.tick() <= 2L && cached.desired() != null
                && cached.desired().distanceTo(desired) <= 0.15D
                && finiteVec(cached.resolved()) && isSafeFeetPosition(player, cached.resolved())
                && isClearPath(player, current, cached.resolved())) {
            return cached.resolved();
        }
        double[] horizontal = {0.22D, 0.48D, 0.76D};
        Vec3 best = current;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (double radius : horizontal) {
            for (int axis = 0; axis < 8; axis++) {
                double angle = axis * Math.PI / 4.0D;
                Vec3 candidate = desired.add(Math.cos(angle) * radius, 0.0D, Math.sin(angle) * radius);
                if (!finiteVec(candidate) || !isSafeFeetPosition(player, candidate)
                        || !isClearPath(player, current, candidate)) {
                    continue;
                }
                double distance = candidate.distanceToSqr(desired);
                if (distance < bestDistance) {
                    best = candidate;
                    bestDistance = distance;
                }
            }
        }
        if (!finiteVec(best)) {
            best = current;
        }
        REACHABILITY_CACHE.put(player.getUUID(), new ReachabilityCache(tick, desired, best));
        return best;
    }

    private static Vec3 clampWorldPosition(Vec3 position) {
        if (!finiteVec(position)) {
            return Vec3.ZERO;
        }
        return new Vec3(Mth.clamp(position.x, -30_000_000.0D, 30_000_000.0D),
                Mth.clamp(position.y, -30_000_000.0D, 30_000_000.0D),
                Mth.clamp(position.z, -30_000_000.0D, 30_000_000.0D));
    }

    private static boolean isSafeFeetPosition(ServerPlayer player, Vec3 feet) {
        if (player == null || player.level() == null || !finiteVec(feet)) {
            return false;
        }
        AABB box = player.getBoundingBox().move(feet.subtract(player.position()));
        return player.level().noCollision(player, box);
    }

    private static boolean isClearPath(ServerPlayer player, Vec3 from, Vec3 to) {
        if (player == null || !finiteVec(from) || !finiteVec(to)) {
            return false;
        }
        double distance = from.distanceTo(to);
        if (!Double.isFinite(distance) || distance > MAX_PATH_CHECK_DISTANCE) {
            return false;
        }
        int steps = Math.max(1, (int) Math.ceil(distance / 0.45D));
        for (int i = 1; i <= steps; i++) {
            Vec3 point = from.lerp(to, i / (double) steps);
            if (!isSafeFeetPosition(player, point)) {
                return false;
            }
        }
        return true;
    }

    private static void recordPairHistory(String key, ServerPlayer active,
                                          ServerPlayer passive, Vec3 sharedHandPoint) {
        if (key == null || active == null || passive == null || sharedHandPoint == null) {
            return;
        }
        ArrayDeque<HoldPairHistoryEntry> history = PAIR_HISTORY.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (history) {
            history.addLast(new HoldPairHistoryEntry(active.level().getGameTime(), active.position(), passive.position(),
                    active.getDeltaMovement(), passive.getDeltaMovement(), sharedHandPoint));
            while (history.size() > PAIR_HISTORY_TICKS) {
                history.removeFirst();
            }
        }
    }

    private static double inputFreshness(ServerPlayer player, InputSample sample) {
        if (player == null || player.level() == null) {
            return 0.0D;
        }
        long receivedAt = sample != null
                ? sample.arrivalTick()
                : INPUT_ARRIVAL_TICKS.getOrDefault(player.getUUID(), Long.MIN_VALUE);
        if (receivedAt == Long.MIN_VALUE) {
            return 1.0D;
        }
        long age = Math.max(0L, player.level().getGameTime() - receivedAt);
        if (age <= 2L) {
            return 1.0D;
        }
        if (age >= 10L) {
            return 0.0D;
        }
        return 1.0D - (age - 2L) / 8.0D;
    }

    private static void logAnchorDebug(String key, ServerPlayer leader, ServerPlayer follower,
                                       Vec3 anchorPosition, Vec3 anchorVelocity, Vec3 desiredEndpoint,
                                       Vec3 leaderTarget, Vec3 followerTarget,
                                       Vec3 leaderIntent, Vec3 followerIntent, boolean useVerticalLead,
                                       String verticalLeadReason,
                                       Vec3 leaderCorrection, Vec3 followerCorrection,
                                       double relativeDistance, double relativeSpeed,
                                       double tension, boolean settled) {
        if (leader == null || leader.level() == null || leader.level().getGameTime() % ANCHOR_DEBUG_INTERVAL_TICKS != 0L) {
            return;
        }

        Vec3 anchorError = desiredEndpoint == null ? Vec3.ZERO : desiredEndpoint.subtract(anchorPosition);
        Vec3 leaderDelta = leaderTarget == null ? Vec3.ZERO : leaderTarget.subtract(leader.position());
        Vec3 followerDelta = followerTarget == null ? Vec3.ZERO : followerTarget.subtract(follower.position());
        LOGGER.info("[HoldHandsAnchor] key={} vertical={} reason={} settled={} relDistance={} relSpeed={} tension={} "
                        + "heightDiff={} targetFeetDistance={} "
                        + "anchor={} anchorVel={} endpointError={} "
                        + "leader={} leaderState={} leaderVel={} leaderIntent={} leaderDelta={} leaderCorrection={} "
                        + "follower={} followerState={} followerVel={} followerIntent={} followerDelta={} followerCorrection={}",
                key, useVerticalLead, verticalLeadReason, settled,
                String.format("%.3f", relativeDistance), String.format("%.3f", relativeSpeed),
                String.format("%.3f", tension),
                String.format("%.3f", Math.abs(leader.getY() - follower.getY())),
                String.format("%.3f", horizontalDistance(leaderTarget, followerTarget)),
                shortVec(anchorPosition), shortVec(anchorVelocity), shortVec(anchorError),
                leader.getName().getString(), playerInputState(leader), shortVec(leader.getDeltaMovement()), shortVec(leaderIntent),
                shortVec(leaderDelta), shortVec(leaderCorrection),
                follower.getName().getString(), playerInputState(follower), shortVec(follower.getDeltaMovement()), shortVec(followerIntent),
                shortVec(followerDelta), shortVec(followerCorrection));
    }

    private static String shortVec(Vec3 value) {
        if (value == null) {
            return "null";
        }
        return String.format("(%.3f, %.3f, %.3f)", value.x, value.y, value.z);
    }

    private static String playerInputState(ServerPlayer player) {
        if (player == null) {
            return "null";
        }
        Input input = player.getLastClientInput();
        return "flying=" + player.getAbilities().flying
                + ",onGround=" + player.onGround()
                + ",jump=" + input.jump()
                + ",sneak=" + input.shift()
                + ",forward=" + input.forward()
                + ",backward=" + input.backward()
                + ",left=" + input.left()
                + ",right=" + input.right()
                + ",sprint=" + input.sprint();
    }

    private static boolean hasExplicitVerticalInput(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        Input input = player.getLastClientInput();
        if (player.getAbilities().flying) {
            return input.jump() || input.shift();
        }
        return input.jump() && player.onGround();
    }

    private static String verticalLeadReason(ServerPlayer leader, ServerPlayer follower) {
        String leaderReason = verticalLeadReasonFor(leader, follower);
        if (!"none".equals(leaderReason)) {
            return "leader:" + leaderReason;
        }
        String followerReason = verticalLeadReasonFor(follower, leader);
        if (!"none".equals(followerReason)) {
            return "follower:" + followerReason;
        }
        return "none";
    }

    private static String verticalLeadReasonFor(ServerPlayer player, ServerPlayer partner) {
        if (player == null) {
            return "none";
        }
        Input input = player.getLastClientInput();
        if (player.getAbilities().flying && input.jump()) {
            return "fly_jump";
        }
        if (player.getAbilities().flying && input.shift()) {
            return "fly_sneak";
        }
        if (!player.getAbilities().flying && input.jump() && player.onGround()) {
            return "ground_jump";
        }
        if (partner != null && Math.abs(player.getY() - partner.getY()) >= VERTICAL_LEAD_MIN_HEIGHT
                && (!player.onGround() || !partner.onGround())) {
            return "air_height_diff";
        }
        return "none";
    }

    private static Vec3 enforceMutualRigidLink(ServerPlayer leader, ServerPlayer follower,
                                                float holdBodyYaw, double defaultDistance,
                                                Vec3 previousSharedHandPoint) {
        float leaderBodyYaw = leader.getVisualRotationYInDegrees();
        float followerBodyYaw = holdBodyYaw;
        Vec3 leaderShoulder = HoldHandsLinkGeometry.shoulderWorld(leader.position(), leaderBodyYaw,
                HoldHandsSkeletalPose.ACTIVE_ROLE_HAND);
        Vec3 followerShoulder = HoldHandsLinkGeometry.shoulderWorld(follower.position(), followerBodyYaw,
                HoldHandsSkeletalPose.PASSIVE_ROLE_HAND);
        double shoulderDistance = leaderShoulder.distanceTo(followerShoulder);
        double maxLinkDistance = HoldHandsLinkGeometry.NATURAL_MAX_SHOULDER_DISTANCE;
        double bodyDistance = HoldHandsLinkGeometry.horizontalDistance(leader.position(), follower.position());
        double tautness = Mth.clamp(shoulderDistance / Math.max(0.000001D, maxLinkDistance), 0.0D, 1.0D);
        boolean tautLink = tautness >= TAUT_FORCE_START;

        Vec3 desiredOffset = desiredPairOffset(leader, follower, holdBodyYaw);
        Vec3 currentOffset = follower.position().subtract(leader.position());
        Vec3 offsetError = desiredOffset.subtract(currentOffset);
        if (bodyDistance < HoldHandsLinkGeometry.MIN_BODY_DISTANCE) {
            offsetError = pushApartError(leader, follower, holdBodyYaw, HoldHandsLinkGeometry.MIN_BODY_DISTANCE);
        }

        if (offsetError.length() >= MUTUAL_TELEPORT_DISTANCE) {
            Vec3 center = leader.position().add(follower.position()).scale(0.5D);
            Vec3 leaderTarget = center.subtract(desiredOffset.scale(0.5D));
            Vec3 followerTarget = center.add(desiredOffset.scale(0.5D));
            leader.teleportTo(leaderTarget.x, leaderTarget.y, leaderTarget.z);
            follower.teleportTo(followerTarget.x, followerTarget.y, followerTarget.z);
            Vec3 sharedVelocity = leader.getDeltaMovement().add(follower.getDeltaMovement());
            leader.setDeltaMovement(sharedVelocity);
            follower.setDeltaMovement(sharedVelocity);
            leader.hurtMarked = true;
            follower.hurtMarked = true;
            boolean useVerticalEndpoint = shouldUseVerticalPositionLead(leader, follower);
            return solveSharedHandPoint(leaderTarget, followerTarget,
                    endpointMotion(sharedVelocity, useVerticalEndpoint),
                    endpointMotion(sharedVelocity, useVerticalEndpoint),
                    leaderBodyYaw, followerBodyYaw, defaultDistance, previousSharedHandPoint);
        }

        Vec3 leaderVelocity = leader.getDeltaMovement();
        Vec3 followerVelocity = follower.getDeltaMovement();
        Vec3 sharedVelocity = leaderVelocity.add(followerVelocity);
        Vec3 correction = HoldHandsLinkGeometry.clampSpeed(
                offsetError.scale(tautLink ? TAUT_POSITION_STIFFNESS : MUTUAL_POSITION_STIFFNESS),
                tautLink ? TAUT_MAX_SPEED : MUTUAL_MAX_CORRECTION_SPEED);
        Vec3 damping = relativeDampingCorrection(offsetError, followerVelocity.subtract(leaderVelocity), tautLink);
        correction = HoldHandsLinkGeometry.clampSpeed(correction.add(damping),
                tautLink ? TAUT_MAX_SPEED : MUTUAL_MAX_CORRECTION_SPEED);

        Vec3 leaderTargetVelocity = sharedVelocity.subtract(correction.scale(0.5D));
        Vec3 followerTargetVelocity = sharedVelocity.add(correction.scale(0.5D));
        applyBoundedVelocityImpulse(leader, leaderTargetVelocity, 0.35D);
        applyBoundedVelocityImpulse(follower, followerTargetVelocity, 0.35D);
        if (shouldUseVerticalPositionLead(leader, follower)) {
            follower.fallDistance = Math.min(follower.fallDistance, leader.fallDistance);
        }

        Vec3 predictedLeaderFeet = leader.position().add(leaderTargetVelocity);
        Vec3 predictedFollowerFeet = follower.position().add(followerTargetVelocity);
        boolean useVerticalEndpoint = shouldUseVerticalPositionLead(leader, follower);
        return solveSharedHandPoint(predictedLeaderFeet, predictedFollowerFeet,
                endpointMotion(leaderTargetVelocity, useVerticalEndpoint),
                endpointMotion(followerTargetVelocity, useVerticalEndpoint),
                leaderBodyYaw, followerBodyYaw, defaultDistance, previousSharedHandPoint);
    }

    private static Vec3 desiredPairOffset(ServerPlayer leader, ServerPlayer follower, float holdBodyYaw) {
        Vec3 horizontalOffset = HoldHandsLinkGeometry.defaultFollowerOffset(holdBodyYaw);
        double verticalOffset = shouldUseVerticalPositionLead(leader, follower)
                ? Mth.clamp(follower.getY() - leader.getY(), -HoldHandsLinkGeometry.ARM_REACH, HoldHandsLinkGeometry.ARM_REACH)
                : 0.0D;
        return new Vec3(horizontalOffset.x, verticalOffset, horizontalOffset.z);
    }

    private static Vec3 pushApartError(ServerPlayer leader, ServerPlayer follower,
                                        float holdBodyYaw, double minimumDistance) {
        Vec3 currentOffset = follower.position().subtract(leader.position());
        Vec3 horizontal = new Vec3(currentOffset.x, 0.0D, currentOffset.z);
        Vec3 axis = horizontal.horizontalDistanceSqr() <= 0.000001D
                ? HoldHandsLinkGeometry.defaultFollowerOffset(holdBodyYaw).normalize()
                : horizontal.normalize();
        Vec3 desiredOffset = axis.scale(minimumDistance);
        return desiredOffset.subtract(horizontal);
    }

    private static Vec3 relativeDampingCorrection(Vec3 offsetError, Vec3 relativeVelocity, boolean tautLink) {
        if (offsetError == null || relativeVelocity == null || offsetError.lengthSqr() <= 0.000001D) {
            return Vec3.ZERO;
        }

        Vec3 axis = offsetError.normalize();
        double alongVelocity = relativeVelocity.dot(axis);
        double damping = tautLink ? MUTUAL_TAUT_RELATIVE_DAMPING : MUTUAL_RELATIVE_DAMPING;
        return axis.scale(-alongVelocity * damping);
    }

    private static Vec3 applyFollowerPositionStep(ServerPlayer leader, ServerPlayer follower,
                                                   Vec3 desiredFeet, Vec3 delta, boolean tautLink) {
        double horizontalError = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        double deadband = tautLink ? TAUT_POSITION_STEP_DEADBAND : FOLLOW_POSITION_STEP_DEADBAND;
        if (horizontalError <= deadband) {
            return delta;
        }

        Vec3 leaderVelocity = leader.getDeltaMovement();
        double leaderSpeed = Math.sqrt(leaderVelocity.x * leaderVelocity.x + leaderVelocity.z * leaderVelocity.z);
        double maxStep = Mth.clamp(FOLLOW_POSITION_MIN_STEP + leaderSpeed * 1.35D + horizontalError * 0.18D,
                FOLLOW_POSITION_MIN_STEP, tautLink ? TAUT_POSITION_MAX_STEP : FOLLOW_POSITION_MAX_STEP);
        double step = Math.min(horizontalError - deadband, maxStep);
        double scale = step / Math.max(0.000001D, horizontalError);

        Vec3 current = follower.position();
        double nextX = current.x + delta.x * scale;
        double nextY = current.y;
        double nextZ = current.z + delta.z * scale;
        if (shouldUseVerticalPositionLead(leader, follower) && Math.abs(delta.y) > 0.12D) {
            nextY += Mth.clamp(delta.y, -maxStep, maxStep);
        }

        Vec3 reachable = resolveReachableFeet(follower, new Vec3(nextX, nextY, nextZ));
        follower.teleportTo(reachable.x, reachable.y, reachable.z);
        return desiredFeet.subtract(new Vec3(nextX, nextY, nextZ));
    }

    private static void applyBoundedVelocityImpulse(ServerPlayer player, Vec3 desiredVelocity,
                                                     double gain) {
        if (player == null || desiredVelocity == null) {
            return;
        }
        Vec3 current = player.getDeltaMovement();
        Vec3 delta = desiredVelocity.subtract(current).scale(gain * constraintScale());
        Vec3 impulse = HoldHandsLinkGeometry.clampSpeed(delta, 0.45D);
        if (impulse.lengthSqr() <= 0.000001D) {
            return;
        }
        player.setDeltaMovement(current.add(impulse));
        player.hurtMarked = true;
    }

    private static Vec3 solveSharedHandPoint(ServerPlayer leader, ServerPlayer follower,
                                              double defaultDistance) {
        return solveSharedHandPoint(leader, follower, defaultDistance,
                HoldHandsSkeletalPose.ACTIVE_ROLE_HAND, HoldHandsSkeletalPose.PASSIVE_ROLE_HAND);
    }

    private static Vec3 solveSharedHandPoint(ServerPlayer leader, ServerPlayer follower,
                                              double defaultDistance,
                                              HoldHandsSkeletalPose.HandSide leaderSide,
                                              HoldHandsSkeletalPose.HandSide followerSide) {
        boolean useVerticalEndpoint = shouldUseVerticalPositionLead(leader, follower);
        return solveSharedHandPoint(leader.position(), follower.position(),
                endpointMotion(inputIntentVelocity(leader), useVerticalEndpoint),
                endpointMotion(inputIntentVelocity(follower), useVerticalEndpoint),
                leader.getVisualRotationYInDegrees(), follower.getVisualRotationYInDegrees(), defaultDistance, null, leaderSide, followerSide);
    }

    private static Vec3 solveSharedHandPoint(Vec3 leaderFeet, Vec3 followerFeet,
                                               Vec3 leaderVelocity, Vec3 followerVelocity,
                                               float leaderBodyYaw, float followerBodyYaw, double defaultDistance,
                                               Vec3 previousSharedHandPoint) {
        return solveSharedHandPoint(leaderFeet, followerFeet, leaderVelocity, followerVelocity,
                leaderBodyYaw, followerBodyYaw, defaultDistance, previousSharedHandPoint,
                HoldHandsSkeletalPose.ACTIVE_ROLE_HAND, HoldHandsSkeletalPose.PASSIVE_ROLE_HAND);
    }

    private static Vec3 solveSharedHandPoint(Vec3 leaderFeet, Vec3 followerFeet,
                                               Vec3 leaderVelocity, Vec3 followerVelocity,
                                               float leaderBodyYaw, float followerBodyYaw, double defaultDistance,
                                               Vec3 previousSharedHandPoint,
                                               HoldHandsSkeletalPose.HandSide leaderSide,
                                               HoldHandsSkeletalPose.HandSide followerSide) {
        Vec3 leaderShoulder = HoldHandsLinkGeometry.shoulderWorld(leaderFeet, leaderBodyYaw, leaderSide);
        Vec3 followerShoulder = HoldHandsLinkGeometry.shoulderWorld(followerFeet, followerBodyYaw, followerSide);
        float stretch = stretchRatio(leaderFeet, followerFeet, defaultDistance);
        Vec3 desired = HoldHandsLinkGeometry.dynamicEndpoint(leaderFeet, followerFeet,
                leaderVelocity, followerVelocity, leaderBodyYaw, followerBodyYaw, stretch, leaderSide, followerSide);
        boolean verticalEndpoint = usesVerticalEndpointMotion(leaderVelocity, followerVelocity);
        if (!verticalEndpoint) {
            desired = clampGroundedEndpointHeight(desired, leaderFeet, followerFeet, leaderBodyYaw, followerBodyYaw);
        }
        Vec3 reference = verticalEndpoint ? previousSharedHandPoint
                : clampGroundedEndpointHeight(previousSharedHandPoint, leaderFeet, followerFeet,
                leaderBodyYaw, followerBodyYaw);
        Vec3 target = HoldHandsLinkGeometry.hardLinkedEndpoint(leaderShoulder, HoldHandsLinkGeometry.ARM_REACH,
                followerShoulder, HoldHandsLinkGeometry.ARM_REACH, desired, reference);

        for (int i = 0; i < 3; i++) {
            Vec3 leaderTarget = HoldHandsLinkGeometry.constrainEndpointForArm(target, leaderShoulder, leaderBodyYaw,
                    leaderSide, HoldHandsLinkGeometry.ARM_REACH);
            Vec3 followerTarget = HoldHandsLinkGeometry.constrainEndpointForArm(target, followerShoulder, followerBodyYaw,
                    followerSide, HoldHandsLinkGeometry.ARM_REACH);
            desired = leaderTarget.add(followerTarget).scale(0.5D);
            if (!verticalEndpoint) {
                desired = clampGroundedEndpointHeight(desired, leaderFeet, followerFeet,
                        leaderBodyYaw, followerBodyYaw);
            }
            target = HoldHandsLinkGeometry.hardLinkedEndpoint(leaderShoulder, HoldHandsLinkGeometry.ARM_REACH,
                    followerShoulder, HoldHandsLinkGeometry.ARM_REACH, desired, target);
        }

        return target;
    }

    private static Vec3 clampGroundedEndpointHeight(Vec3 point, Vec3 leaderFeet, Vec3 followerFeet,
                                                     float leaderBodyYaw, float followerBodyYaw) {
        if (point == null) {
            return null;
        }

        double naturalY = HoldHandsLinkGeometry.palmWorld(leaderFeet, leaderBodyYaw,
                HoldHandsSkeletalPose.ACTIVE_ROLE_HAND)
                .add(HoldHandsLinkGeometry.palmWorld(followerFeet, followerBodyYaw,
                        HoldHandsSkeletalPose.PASSIVE_ROLE_HAND))
                .scale(0.5D).y;
        double minY = naturalY - GROUNDED_ENDPOINT_MAX_DROP;
        double maxY = naturalY + GROUNDED_ENDPOINT_MAX_LIFT;
        return new Vec3(point.x, Mth.clamp(point.y, minY, maxY), point.z);
    }

    private static float stretchRatio(Vec3 leaderFeet, Vec3 followerFeet, double defaultDistance) {
        double distance = leaderFeet.distanceTo(followerFeet);
        double stretchStart = Math.max(HoldHandsLinkGeometry.MIN_BODY_DISTANCE, defaultDistance) + 0.08D;
        if (distance <= stretchStart) {
            return 0.0F;
        }

        double stretchRange = Math.max(0.000001D, HoldHandsLinkGeometry.ARM_REACH);
        return Mth.clamp((float) ((distance - stretchStart) / stretchRange), 0.0F, 1.0F);
    }

    private static Vec3 desiredFollowerFeet(ServerPlayer leader, ServerPlayer follower, float holdBodyYaw) {
        Vec3 defaultFeet = leader.position().add(HoldHandsLinkGeometry.defaultFollowerOffset(holdBodyYaw));
        Vec3 leaderVelocity = leader.getDeltaMovement();
        Vec3 positionalVelocity = shouldUseVerticalPositionLead(leader, follower)
                ? leaderVelocity
                : new Vec3(leaderVelocity.x, 0.0D, leaderVelocity.z);
        positionalVelocity = smoothVelocityLead(positionalVelocity);
        if (positionalVelocity.lengthSqr() <= 0.000001D) {
            return defaultFeet;
        }

        return defaultFeet.add(positionalVelocity.scale(0.55D));
    }

    private static Vec3 smoothVelocityLead(Vec3 velocity) {
        double speed = velocity.length();
        if (speed <= 0.025D) {
            return Vec3.ZERO;
        }
        double t = Mth.clamp((speed - 0.025D) / 0.22D, 0.0D, 1.0D);
        double weight = t * t * (3.0D - 2.0D * t);
        return velocity.scale(weight);
    }

    private static Vec3 endpointMotion(Vec3 velocity, boolean includeVertical) {
        if (velocity == null) {
            return Vec3.ZERO;
        }
        return includeVertical ? velocity : new Vec3(velocity.x, 0.0D, velocity.z);
    }

    private static boolean shouldUseVerticalPositionLead(ServerPlayer leader, ServerPlayer follower) {
        return !"none".equals(verticalLeadReason(leader, follower));
    }

    private static boolean usesVerticalPositionLead(ServerPlayer player, ServerPlayer partner) {
        return !"none".equals(verticalLeadReasonFor(player, partner));
    }

    private static boolean usesVerticalEndpointMotion(Vec3 leaderVelocity, Vec3 followerVelocity) {
        double leaderY = leaderVelocity == null ? 0.0D : Math.abs(leaderVelocity.y);
        double followerY = followerVelocity == null ? 0.0D : Math.abs(followerVelocity.y);
        return Math.max(leaderY, followerY) >= VERTICAL_LEAD_MIN_SPEED;
    }

    private static Vec3 projectFollowerToShoulderDistance(ServerPlayer leader, ServerPlayer follower,
                                                           float leaderBodyYaw, float followerBodyYaw, double distance) {
        Vec3 leaderShoulder = HoldHandsLinkGeometry.shoulderWorld(leader.position(), leaderBodyYaw,
                HoldHandsSkeletalPose.ACTIVE_ROLE_HAND);
        Vec3 followerShoulder = HoldHandsLinkGeometry.shoulderWorld(follower.position(), followerBodyYaw,
                HoldHandsSkeletalPose.PASSIVE_ROLE_HAND);
        Vec3 axis = followerShoulder.subtract(leaderShoulder);
        if (axis.lengthSqr() <= 0.000001D) {
            axis = HoldHandsLinkGeometry.defaultFollowerOffset(leaderBodyYaw).normalize();
        } else {
            axis = axis.normalize();
        }

        Vec3 targetShoulder = leaderShoulder.add(axis.scale(distance));
        Vec3 followerShoulderLocal = HoldHandsLinkGeometry.shoulderSocket(HoldHandsSkeletalPose.PASSIVE_ROLE_HAND);
        return targetShoulder.subtract(HoldHandsLinkGeometry.bodyLocalToWorldVector(followerShoulderLocal, followerBodyYaw));
    }

    private static Vec3 projectFollowerToMinimumBodyDistance(ServerPlayer leader, ServerPlayer follower,
                                                              float holdBodyYaw) {
        Vec3 offset = follower.position().subtract(leader.position());
        Vec3 horizontal = new Vec3(offset.x, 0.0D, offset.z);
        Vec3 axis = horizontal.horizontalDistanceSqr() <= 0.000001D
                ? HoldHandsLinkGeometry.defaultFollowerOffset(holdBodyYaw).normalize()
                : horizontal.normalize();
        return leader.position().add(axis.scale(HoldHandsLinkGeometry.MIN_BODY_DISTANCE));
    }

    private static float stepTowardsAngle(float current, float target, float maxStep) {
        float delta = Mth.wrapDegrees(target - current);
        if (Math.abs(delta) <= maxStep) {
            return Mth.wrapDegrees(target);
        }
        return Mth.wrapDegrees(current + Math.copySign(maxStep, delta));
    }

    private static double horizontalDistance(Vec3 first, Vec3 second) {
        if (first == null || second == null) {
            return 0.0D;
        }
        double dx = first.x - second.x;
        double dz = first.z - second.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static String pairKey(UUID first, UUID second) {
        if (first == null || second == null) {
            return String.valueOf(first) + "|" + second;
        }

        return first.compareTo(second) <= 0
                ? first + "|" + second
                : second + "|" + first;
    }

    private static double smoothUnit(double value) {
        double t = Mth.clamp(value, 0.0D, 1.0D);
        return t * t * (3.0D - 2.0D * t);
    }

    private record HoldHandData(HoldHandsSkeletalPose.HoldRole role,
                                HoldHandsSkeletalPose.HandSide handSide, UUID partnerUuid, double defaultDistance,
                                float holdBodyYaw, Vec3 sharedHandPoint, Vec3 lastLeaderPos) {
        private HoldHandData withHoldBodyYaw(float holdBodyYaw, Vec3 lastLeaderPos) {
            return new HoldHandData(role, handSide, partnerUuid, defaultDistance, holdBodyYaw, sharedHandPoint,
                    lastLeaderPos == null ? this.lastLeaderPos : lastLeaderPos);
        }

        private HoldHandData withSharedHandPoint(Vec3 sharedHandPoint) {
            return new HoldHandData(role, handSide, partnerUuid, defaultDistance, holdBodyYaw,
                    sharedHandPoint == null ? Vec3.ZERO : sharedHandPoint, lastLeaderPos);
        }
    }

    private record PairCenterResult(Vec3 center, Vec3 velocity) {
    }

    private record HandPairChoice(HoldHandsSkeletalPose.HandSide activeSide,
                                  HoldHandsSkeletalPose.HandSide passiveSide, double score) {
    }

    private record InputSample(int sequence, long arrivalTick, float yaw, Input input) {
    }

    private record HoldPairHistoryEntry(long serverTick, Vec3 activePosition, Vec3 passivePosition,
                                        Vec3 activeVelocity, Vec3 passiveVelocity, Vec3 sharedHandPoint) {
    }

    private record TeleportGuard(long sentTick, Vec3 leaderTarget, Vec3 followerTarget,
                                 long lastWarningTick) {
        private TeleportGuard(long sentTick, Vec3 leaderTarget, Vec3 followerTarget) {
            this(sentTick, leaderTarget, followerTarget, Long.MIN_VALUE);
        }

        private TeleportGuard withLastWarningTick(long tick) {
            return new TeleportGuard(sentTick, leaderTarget, followerTarget, tick);
        }
    }

    private record HoldAnchorState(Vec3 position, Vec3 velocity, Vec3 center, Vec3 centerVelocity,
                                   Vec3 leaderIntent, Vec3 followerIntent,
                                   int verticalTicks, int verticalReleaseTicks,
                                   int teleportTicks, int bootstrapTicks,
                                   double tension, double relativeDistance, double relativeSpeed,
                                   int strainTicks) {
        private HoldAnchorState(Vec3 position, Vec3 velocity) {
            this(position, velocity, null, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO,
                    0, 0, 0, 0, 0.0D, 0.0D, 0.0D, 0);
        }
    }

    private record ReachabilityCache(long tick, Vec3 desired, Vec3 resolved) {
    }
}
