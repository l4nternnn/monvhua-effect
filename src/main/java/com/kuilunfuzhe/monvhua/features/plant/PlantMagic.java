package com.kuilunfuzhe.monvhua.features.plant;

import com.kuilunfuzhe.monvhua.config.GlobalConfigManager;
import com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes;
import com.kuilunfuzhe.monvhua.features.gravity.GravityBlockEntity;
import com.kuilunfuzhe.monvhua.item.config.PlantMagicConfig;
import com.kuilunfuzhe.monvhua.item.plant.PlantMagicItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class PlantMagic {
    private static final int RADIUS = 4;
    private static final int TICK_INTERVAL = 5;
    private static final int RANDOM_TICK_ATTEMPTS = 14;
    private static final int LEAF_PULL_RADIUS = 10;
    private static final int LEAF_TARGET_RADIUS = 4;
    private static final int LEAF_HOLD_TICKS = 200;
    private static final int LEAF_STUCK_MOVE_ATTEMPTS = 4;
    private static final int LEAF_MAX_LIFETIME_TICKS = 20 * 60;
    private static final int MAX_MOVING_LEAVES = 256;
    private static final List<LeafJourney> ACTIVE_LEAF_JOURNEYS = new CopyOnWriteArrayList<>();
    private static final Map<UUID, LeafPullCleanup> ACTIVE_LEAF_PULLS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LEAF_PULL_READY_TICKS = new ConcurrentHashMap<>();
    private static GlobalConfigManager configManager;
    private static final Block[] FLOWERS = {
            Blocks.DANDELION,
            Blocks.POPPY,
            Blocks.AZURE_BLUET,
            Blocks.OXEYE_DAISY,
            Blocks.CORNFLOWER
    };

    private PlantMagic() {
    }

    public static void initialize(GlobalConfigManager manager) {
        configManager = manager;
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickLeafJourneys();
            if (server.getTickCount() % TICK_INTERVAL != 0) {
                return;
            }
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (isHoldingPlantMagic(player) && player.level() instanceof ServerLevel world) {
                    accelerateNearbyPlants(world, player.blockPosition());
                }
            }
        });
    }

    public static boolean startLeafPull(ServerPlayer player) {
        UUID playerId = player.getUUID();
        int stage = getPlayerStage(player);
        PlantMagicConfig config = PlantMagicConfig.getInstance();
        long now = player.getServer() != null ? player.getServer().getTickCount() : player.level().getGameTime();
        long readyTick = LEAF_PULL_READY_TICKS.getOrDefault(playerId, 0L);
        if (now < readyTick) {
            long remainingSeconds = Math.max(1L, (readyTick - now + 19L) / 20L);
            player.displayClientMessage(Component.literal("\u00a7c[Plant] Cooldown: " + remainingSeconds + "s"), true);
            return false;
        }
        if (hasActiveLeafPull(playerId)) {
            player.displayClientMessage(Component.literal("\u00a7a[Plant] Leaves are already moving"), true);
            return false;
        }
        LeafPullCleanup staleCleanup = ACTIVE_LEAF_PULLS.remove(playerId);
        if (staleCleanup != null) {
            staleCleanup.clearRemainingTargets();
        }

        ServerLevel world = player.level();
        List<LeafSource> sources = collectLeafSources(world, player.blockPosition());
        if (sources.isEmpty()) {
            player.displayClientMessage(Component.literal("\u00a7c[Plant] No nearby leaves"), true);
            return false;
        }

        double coverageDot = config.getShellCoverageDot(stage);
        List<BlockPos> targets = buildLeafTargets(world, player, coverageDot);
        if (targets.isEmpty()) {
            player.displayClientMessage(Component.literal("\u00a7c[Plant] No open space ahead"), true);
            return false;
        }

        double moveSpeed = config.getLeafMoveSpeed(stage);
        int count = Math.min(MAX_MOVING_LEAVES, Math.min(sources.size(), targets.size()));
        Set<BlockPos> usedTargets = new HashSet<>();
        Set<BlockPos> movedSources = new HashSet<>();
        for (int i = 0; i < count; i++) {
            movedSources.add(sources.get(i).pos());
        }
        Map<BlockPos, BlockState> protectedLeaves = protectStationaryLeaves(world, sources, movedSources);
        for (int i = 0; i < count; i++) {
            LeafSource source = sources.get(i);
            BlockPos target = targets.get(i);
            usedTargets.add(target);
            world.setBlock(source.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            ACTIVE_LEAF_JOURNEYS.add(new LeafJourney(playerId, world, source.pos(), source.state(), target, moveSpeed));
        }
        ACTIVE_LEAF_PULLS.put(playerId, new LeafPullCleanup(world, usedTargets, protectedLeaves));
        int cooldownTicks = config.getCooldownTicks(stage);
        if (cooldownTicks > 0) {
            LEAF_PULL_READY_TICKS.put(playerId, now + cooldownTicks);
        } else {
            LEAF_PULL_READY_TICKS.remove(playerId);
        }
        world.playSound(null, player.blockPosition(), SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 1.0F, 0.65F);
        player.displayClientMessage(Component.literal("\u00a7a[Plant] Moving " + count + " leaf blocks"), true);
        return true;
    }

    private static Map<BlockPos, BlockState> protectStationaryLeaves(ServerLevel world, List<LeafSource> sources, Set<BlockPos> movedSources) {
        Map<BlockPos, BlockState> protectedLeaves = new HashMap<>();
        for (LeafSource source : sources) {
            if (movedSources.contains(source.pos())) {
                continue;
            }
            BlockState currentState = world.getBlockState(source.pos());
            if (!currentState.is(BlockTags.LEAVES)) {
                continue;
            }
            BlockState protectedState = asNonDecayingLeaf(currentState);
            if (!protectedState.equals(currentState)) {
                protectedLeaves.put(source.pos(), currentState);
                world.setBlock(source.pos(), protectedState, Block.UPDATE_ALL);
            }
        }
        return protectedLeaves;
    }

    private static BlockState asNonDecayingLeaf(BlockState state) {
        return state.hasProperty(BlockStateProperties.PERSISTENT) ? state.setValue(BlockStateProperties.PERSISTENT, true) : state;
    }

    public static int getCooldownTicks(ServerPlayer player) {
        return PlantMagicConfig.getInstance().getCooldownTicks(getPlayerStage(player));
    }

    private static int getPlayerStage(ServerPlayer player) {
        return configManager != null ? Evil_Eyes.getPlayerStage(player, configManager) : 1;
    }

    private static boolean isHoldingPlantMagic(Player player) {
        return isPlantMagicStack(player.getMainHandItem()) || isPlantMagicStack(player.getOffhandItem());
    }

    private static boolean isPlantMagicStack(ItemStack stack) {
        return stack.getItem() == PlantMagicItems.PLANT_WAND;
    }

    private static boolean hasActiveLeafPull(UUID owner) {
        for (LeafJourney journey : ACTIVE_LEAF_JOURNEYS) {
            if (journey.owner().equals(owner)) {
                return true;
            }
        }
        return false;
    }

    private static void tickLeafJourneys() {
        for (LeafJourney journey : ACTIVE_LEAF_JOURNEYS) {
            if (journey.tick()) {
                ACTIVE_LEAF_JOURNEYS.remove(journey);
            }
        }
        cleanupFinishedLeafPulls();
    }

    private static void cleanupFinishedLeafPulls() {
        Set<UUID> activeOwners = new HashSet<>();
        for (LeafJourney journey : ACTIVE_LEAF_JOURNEYS) {
            activeOwners.add(journey.owner());
        }

        for (Map.Entry<UUID, LeafPullCleanup> entry : ACTIVE_LEAF_PULLS.entrySet()) {
            if (!activeOwners.contains(entry.getKey())) {
                entry.getValue().clearRemainingTargets();
                ACTIVE_LEAF_PULLS.remove(entry.getKey(), entry.getValue());
            }
        }
    }

    private static List<LeafSource> collectLeafSources(ServerLevel world, BlockPos center) {
        List<LeafSource> sources = new ArrayList<>();
        int radiusSq = LEAF_PULL_RADIUS * LEAF_PULL_RADIUS;
        for (int x = -LEAF_PULL_RADIUS; x <= LEAF_PULL_RADIUS; x++) {
            for (int y = -LEAF_PULL_RADIUS; y <= LEAF_PULL_RADIUS; y++) {
                for (int z = -LEAF_PULL_RADIUS; z <= LEAF_PULL_RADIUS; z++) {
                    if (x * x + y * y + z * z > radiusSq) {
                        continue;
                    }
                    BlockPos pos = center.offset(x, y, z);
                    BlockState state = world.getBlockState(pos);
                    if (state.is(BlockTags.LEAVES)) {
                        sources.add(new LeafSource(pos.immutable(), state));
                    }
                }
            }
        }
        sources.sort(Comparator.comparingDouble(source -> source.pos().distSqr(center)));
        return sources;
    }

    private static List<BlockPos> buildLeafTargets(ServerLevel world, ServerPlayer player, double coverageDot) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F).normalize();
        BlockPos center = BlockPos.containing(eye);
        Set<BlockPos> unique = new HashSet<>();
        List<BlockPos> targets = new ArrayList<>();
        int radius = LEAF_TARGET_RADIUS;
        double radiusSq = radius * radius;
        for (int x = -radius - 1; x <= radius + 1; x++) {
            for (int y = -radius - 1; y <= radius + 1; y++) {
                for (int z = -radius - 1; z <= radius + 1; z++) {
                    BlockPos pos = center.offset(x, y, z);
                    if (!blockIntersectsSphereSurface(pos, eye, radiusSq)) {
                        continue;
                    }
                    Vec3 toPos = pos.getCenter().subtract(eye);
                    if (toPos.lengthSqr() <= 0.0001D) {
                        continue;
                    }
                    Vec3 normal = toPos.normalize();
                    if (normal.dot(look) < coverageDot || !world.getBlockState(pos).canBeReplaced()) {
                        continue;
                    }
                    if (unique.add(pos.immutable())) {
                        targets.add(pos.immutable());
                    }
                }
            }
        }
        targets.sort(Comparator
                .comparingDouble((BlockPos pos) -> -pos.getCenter().subtract(eye).normalize().dot(look))
                .thenComparingDouble(pos -> Math.abs(pos.getCenter().distanceToSqr(eye) - radius * radius)));
        return targets;
    }

    private static boolean blockIntersectsSphereSurface(BlockPos pos, Vec3 center, double radiusSq) {
        double minSq = squaredDistanceToBox(center.x, pos.getX(), pos.getX() + 1.0D)
                + squaredDistanceToBox(center.y, pos.getY(), pos.getY() + 1.0D)
                + squaredDistanceToBox(center.z, pos.getZ(), pos.getZ() + 1.0D);
        if (minSq > radiusSq) {
            return false;
        }

        double maxSq = maxSquaredDistanceToBoxAxis(center.x, pos.getX(), pos.getX() + 1.0D)
                + maxSquaredDistanceToBoxAxis(center.y, pos.getY(), pos.getY() + 1.0D)
                + maxSquaredDistanceToBoxAxis(center.z, pos.getZ(), pos.getZ() + 1.0D);
        return maxSq >= radiusSq;
    }

    private static double squaredDistanceToBox(double value, double min, double max) {
        if (value < min) {
            double distance = min - value;
            return distance * distance;
        }
        if (value > max) {
            double distance = value - max;
            return distance * distance;
        }
        return 0.0D;
    }

    private static double maxSquaredDistanceToBoxAxis(double value, double min, double max) {
        double toMin = value - min;
        double toMax = value - max;
        return Math.max(toMin * toMin, toMax * toMax);
    }

    private static void accelerateNearbyPlants(ServerLevel world, BlockPos center) {
        RandomSource random = world.getRandom();
        for (int i = 0; i < RANDOM_TICK_ATTEMPTS; i++) {
            BlockPos pos = center.offset(
                    random.nextIntBetweenInclusive(-RADIUS, RADIUS),
                    random.nextIntBetweenInclusive(-RADIUS, RADIUS),
                    random.nextIntBetweenInclusive(-RADIUS, RADIUS)
            );
            BlockState state = world.getBlockState(pos);
            if (isCropLike(state)) {
                state.randomTick(world, pos, random);
                if (random.nextInt(3) == 0) {
                    state.randomTick(world, pos, random);
                }
            } else if (state.is(Blocks.GRASS_BLOCK)) {
                state.randomTick(world, pos, random);
                maybeGrowGrassOrFlower(world, pos.above(), random);
            }
        }
    }

    private static boolean isCropLike(BlockState state) {
        return state.getBlock() instanceof CropBlock || state.is(Blocks.NETHER_WART) || state.is(Blocks.COCOA);
    }

    private static void maybeGrowGrassOrFlower(ServerLevel world, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) != 0 || !world.getBlockState(pos).canBeReplaced()) {
            return;
        }

        BlockState state = random.nextInt(4) == 0
                ? FLOWERS[random.nextInt(FLOWERS.length)].defaultBlockState()
                : Blocks.SHORT_GRASS.defaultBlockState();
        if (state.canSurvive(world, pos)) {
            world.setBlock(pos, state, Block.UPDATE_ALL);
        }
    }

    private record LeafSource(BlockPos pos, BlockState state) {
    }

    private record LeafPullCleanup(ServerLevel world, Set<BlockPos> targets, Map<BlockPos, BlockState> protectedLeaves) {
        private void clearRemainingTargets() {
            for (BlockPos target : targets) {
                if (world.getBlockState(target).is(BlockTags.LEAVES)) {
                    world.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            for (Map.Entry<BlockPos, BlockState> entry : protectedLeaves.entrySet()) {
                BlockState currentState = world.getBlockState(entry.getKey());
                if (currentState.is(BlockTags.LEAVES)) {
                    world.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_ALL);
                }
            }
        }
    }

    private static final class LeafJourney {
        private final UUID owner;
        private final ServerLevel world;
        private final BlockState state;
        private final BlockState movingState;
        private final BlockPos origin;
        private final BlockPos target;
        private final double moveSpeed;
        private final int maxLifetimeTicks;
        private int holdTicks;
        private int ageTicks;
        private GravityBlockEntity animationEntity;
        private Phase phase = Phase.INBOUND;

        private LeafJourney(UUID owner, ServerLevel world, BlockPos origin, BlockState state, BlockPos target, double moveSpeed) {
            this.owner = owner;
            this.world = world;
            this.state = state;
            this.movingState = asNonDecayingLeaf(state);
            this.origin = origin.immutable();
            this.target = target.immutable();
            this.moveSpeed = Math.max(0.05D, moveSpeed);
            this.maxLifetimeTicks = Math.max(
                    LEAF_MAX_LIFETIME_TICKS,
                    travelTicks(this.origin, this.target) * 2 + LEAF_HOLD_TICKS + 100
            );
            startTravel(this.origin, this.target);
        }

        private UUID owner() {
            return owner;
        }

        private boolean tick() {
            ageTicks++;
            if (ageTicks > maxLifetimeTicks) {
                return abortAndRestore();
            }

            if (phase == Phase.INBOUND) {
                if (isTravelComplete()) {
                    discardAnimation();
                    if (!placeTarget()) {
                        return abortAndRestore();
                    }
                    phase = Phase.HOLD;
                    holdTicks = 0;
                }
                return false;
            }

            if (phase == Phase.HOLD) {
                holdTicks++;
                if (holdTicks >= LEAF_HOLD_TICKS) {
                    clearTarget();
                    phase = Phase.OUTBOUND;
                    startTravel(target, origin);
                }
                return false;
            }

            if (isTravelComplete()) {
                discardAnimation();
                restoreOrigin();
                return true;
            }
            return false;
        }

        private boolean abortAndRestore() {
            discardAnimation();
            clearTarget();
            restoreOrigin();
            return true;
        }

        private boolean placeTarget() {
            BlockState currentState = world.getBlockState(target);
            if (!currentState.canBeReplaced() && !currentState.is(BlockTags.LEAVES)) {
                return false;
            }
            world.setBlock(target, movingState, Block.UPDATE_ALL);
            return true;
        }

        private void clearTarget() {
            if (!target.equals(origin) && world.getBlockState(target).is(BlockTags.LEAVES)) {
                world.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        private void restoreOrigin() {
            BlockState originState = world.getBlockState(origin);
            if (originState.canBeReplaced() || originState.is(BlockTags.LEAVES)) {
                world.setBlock(origin, state, Block.UPDATE_ALL);
            }
        }

        private void startTravel(BlockPos from, BlockPos to) {
            discardAnimation();
            Vec3 start = renderPosition(from);
            Vec3 end = renderPosition(to);
            int ticks = travelTicks(from, to);
            GravityBlockEntity entity = new GravityBlockEntity(world, start.x, start.y, start.z, movingState, Vec3.ZERO, 0.0D);
            entity.setOwnerUuid(owner);
            entity.setGravityY(0.0D);
            entity.setNoGravity(true);
            entity.setTemporary(ticks + 40);
            entity.setPlaceOrDropOnSettle(false);
            entity.setLinearExtractionTarget(end, ticks);
            entity.setSlowFreeSpin(
                    signedAngularVelocity(world, 0.14D, 0.42D),
                    signedAngularVelocity(world, 0.16D, 0.48D),
                    signedAngularVelocity(world, 0.12D, 0.36D)
            );
            if (world.addFreshEntity(entity)) {
                animationEntity = entity;
            }
        }

        private boolean isTravelComplete() {
            return animationEntity == null || !animationEntity.isAlive() || !animationEntity.isExtracting();
        }

        private void discardAnimation() {
            if (animationEntity != null && animationEntity.isAlive()) {
                animationEntity.discard();
            }
            animationEntity = null;
        }

        private int travelTicks(BlockPos from, BlockPos to) {
            double distance = renderPosition(from).distanceTo(renderPosition(to));
            return Math.max(1, (int) Math.ceil(distance / moveSpeed * 20.0D));
        }

        private static Vec3 renderPosition(BlockPos pos) {
            return new Vec3(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        }

        private static float signedAngularVelocity(ServerLevel world, double min, double max) {
            RandomSource random = world.getRandom();
            double speed = min + random.nextDouble() * Math.max(0.0D, max - min);
            return (float) (random.nextBoolean() ? speed : -speed);
        }
    }

    private enum Phase {
        INBOUND,
        HOLD,
        OUTBOUND
    }
}
