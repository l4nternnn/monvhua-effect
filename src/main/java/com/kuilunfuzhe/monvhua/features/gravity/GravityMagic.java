package com.kuilunfuzhe.monvhua.features.gravity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuilunfuzhe.monvhua.item.config.GravityConfig;
import com.kuilunfuzhe.monvhua.item.gravity.GravityItems;
import com.kuilunfuzhe.monvhua.features.gravity.network.GravityPackets;
import com.kuilunfuzhe.monvhua.features.witchcraft.WitchStage;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ConcurrentHashMap;

public final class GravityMagic {
    public static final double WORLD_GRAVITY = 0.08D;
    public static final double DEFAULT_GRAVITY = WORLD_GRAVITY;
    public static final double MIN_GRAVITY = 0.0D;
    public static final double MAX_GRAVITY = 0.30D;
    public static final int INFINITE_AREA_TICKS = -1;

    public static final int DEFAULT_AREA_HEIGHT = 4;

    private static final int AREA_RADIUS = 10;
    private static final int ISLAND_VERTICAL_RADIUS = 8;
    private static final double UP_SPEED = 0.72D;
    private static final double RIGHT_SPEED = 0.82D;
    private static final int AREA_DURATION_TICKS = 320;
    private static final double INVERTED_WALK_ACCELERATION = 0.10D;
    private static final double INVERTED_SPRINT_ACCELERATION = 0.13D;
    private static final double INVERTED_SNEAK_ACCELERATION = 0.03D;
    private static final double INVERTED_AIR_ACCELERATION = 0.02D;
    private static final double INVERTED_GRAVITY = 0.08D;
    private static final double INVERTED_Y_DRAG = 0.98D;
    private static final double INVERTED_AIR_XZ_DRAG = 0.91D;
    private static final double INVERTED_GROUND_XZ_DRAG = 0.546D;
    private static final double INVERTED_MAX_FALL_UP_SPEED = 3.92D;
    private static final double INVERTED_JUMP_SPEED = -0.42D;
    private static final double INVERTED_CEILING_EPSILON = 0.035D;
    private static final double INVERTED_CEILING_PROBE = 0.09D;
    private static final double INVERTED_STEP_HEIGHT = 0.6D;
    private static final int INVERTED_JUMP_DETACH_TICKS = 8;
    private static final double LIGHTEN_ENTITY_REACH = 32.0D;
    private static final double NORMAL_WORLD_GRAVITY = WORLD_GRAVITY;
    private static final double DIRECTED_PLAYER_GROUND_ACCELERATION = 0.10D;
    private static final double DIRECTED_PLAYER_AIR_ACCELERATION = 0.026D;
    private static final double DIRECTED_PLAYER_VERTICAL_DRAG = 0.98D;
    private static final double DIRECTED_PLAYER_AIR_XZ_DRAG = 0.94D;
    private static final double DIRECTED_PLAYER_BASE_JUMP_SPEED = 0.42D;
    private static final double DIRECTED_PLAYER_JUMP_FORCE_SCALE = 4.5D;
    private static final double DIRECTED_PLAYER_MAX_UP_SPEED = 2.10D;
    private static final double DIRECTED_PLAYER_MAX_DOWN_SPEED = -3.20D;
    private static final double DIRECTED_PLAYER_MAX_HORIZONTAL_SPEED = 1.45D;
    private static final double DIRECTED_GRASS_STOP_DISTANCE = 10.0D;
    private static final double DIRECTED_STONE_STOP_DISTANCE = 6.0D;
    private static final double DIRECTED_DEFAULT_STOP_DISTANCE = 8.0D;
    private static final int BLOCK_SELECT_RADIUS = 2;
    private static final int MAX_SELECTED_BLOCKS = 512;
    private static final int MAX_BLOCK_GROUP_SPAWNS_PER_TICK = 48;
    private static final int HELD_BLOCK_LIFETIME_TICKS = 20 * 180;
    private static final int THROWN_BLOCK_LIFETIME_TICKS = 20 * 90;
    private static final double HELD_BLOCK_BASE_HEIGHT_OFFSET = 3.0D;
    private static final double THROW_BASE_SPEED = 0.95D;
    private static final double THROW_FORCE_SPEED_SCALE = 8.0D;
    private static final double THROW_FORCE_ACCELERATION_SCALE = 0.05D;
    private static final double THROW_MAX_SPEED = 3.0D;
    private static final double THROW_DAMAGE_PADDING = 0.35D;
    private static final int THROW_DAMAGE_COOLDOWN_TICKS = 10;
    private static final int BLOCK_GROUP_MIN_STAGE = 6;
    private static final int SELF_FORCE_DAMAGE_BLOCK_COUNT = 2;
    private static final double SELF_FORCE_DAMAGE_REFERENCE_HARDNESS = 1.5D;
    private static final double SELF_FORCE_GLIDE_COLLISION_MIN_SPEED_LOSS = 0.3D;
    private static final int SELF_FORCE_IMPACT_COOLDOWN_TICKS = 10;
    private static final double EXTRACT_SPEED_MULTIPLIER = 0.8D;
    private static final ResourceLocation EXTRACT_SPEED_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("monvhua", "gravity_extract_speed_multiplier");
    private static final int QUAKE_HINT_TICKS = 60;
    private static final double SELF_FORCE_MAX_SPEED = 1.85D;
    private static final double SELF_FORCE_HORIZONTAL_DAMPING = 0.985D;
    private static final double SELF_FORCE_LANDING_MIN_FALL_SPEED = 0.72D;
    private static final double SELF_FORCE_LANDING_MIN_PROBE_DISTANCE = 0.85D;
    private static final double SELF_FORCE_LANDING_MAX_PROBE_DISTANCE = 7.5D;
    private static final double SELF_FORCE_LANDING_SPEED_LOOKAHEAD = 1.8D;
    private static final double SELF_FORCE_LANDING_EDGE_PADDING = 0.08D;
    private static final double NON_NORMAL_FALL_RESET_DISTANCE = 9.0D;
    private static final double NON_NORMAL_FALL_MIN_SPEED = 0.08D;
    private static final double NON_NORMAL_FALL_SPEED_DECAY_EPSILON = 0.01D;
    private static final double NON_NORMAL_FALL_DIRECTION_DOT_MIN = 0.999D;
    private static final double MAX_GRAVITY_ENERGY = 100.0D;
    private static final int ENERGY_SYNC_INTERVAL_TICKS = 10;
    private static final Map<UUID, LaunchMode> PLAYER_MODES = new ConcurrentHashMap<>();
    private static final Map<UUID, Double> PLAYER_GRAVITY = new ConcurrentHashMap<>();
    private static final Map<UUID, Double> PLAYER_ENERGY = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> ENERGY_SYNC_TICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, ExtractingBlockGroup> EXTRACTING_BLOCK_GROUPS = new ConcurrentHashMap<>();
    private static final Map<UUID, SelfForceMotion> SELF_FORCE_MOTIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> SELF_FORCE_RECOVERY_TICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> SELF_FORCE_IMPACT_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, NonNormalFallState> NON_NORMAL_FALL_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, SurfaceDistanceAnchor> SURFACE_DISTANCE_ANCHORS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> CLIENT_DIRECTED_RECOVERY_TICKS = new ConcurrentHashMap<>();
    private static final Set<UUID> THROWN_GROUP_IMPACTS = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, DirectedEntityGravity> ENTITY_GRAVITY = new ConcurrentHashMap<>();
    private static final Map<UUID, HeldBlockGroup> HELD_BLOCK_GROUPS = new ConcurrentHashMap<>();
    private static final Map<UUID, ThrownBlockData> THROWN_BLOCKS = new ConcurrentHashMap<>();
    private static final Map<String, Integer> THROWN_DAMAGE_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, InvertedPlayerState> SERVER_INVERTED_PLAYER_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, InvertedPlayerState> CLIENT_INVERTED_PLAYER_STATES = new ConcurrentHashMap<>();
    private static final Set<UUID> SURFACE_LOGIC_PLAYERS = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> FORCE_LOGIC_PLAYERS = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Direction> SERVER_SURFACE_GRAVITY_PLAYERS = new ConcurrentHashMap<>();
    private static final Map<UUID, Direction> CLIENT_SURFACE_GRAVITY_PLAYERS = new ConcurrentHashMap<>();
    private static final Map<UUID, SurfaceGravityEngine.SurfaceState> SERVER_SURFACE_PLAYER_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, SurfaceGravityEngine.SurfaceState> CLIENT_SURFACE_PLAYER_STATES = new ConcurrentHashMap<>();
    private static final List<AreaGravityField> AREA_FIELDS = new CopyOnWriteArrayList<>();
    private static final Map<UUID, java.util.ArrayDeque<AreaEdit>> DEBUG_UNDO = new ConcurrentHashMap<>();
    private static final Map<UUID, java.util.ArrayDeque<AreaEdit>> DEBUG_REDO = new ConcurrentHashMap<>();
    private static boolean serverAreasLoaded = false;

    public enum LaunchMode {
        UP,
        RIGHT
    }

    public enum LogicMode {
        FORCE,
        SURFACE
    }

    private static final LogicMode DEFAULT_LOGIC_MODE = LogicMode.SURFACE;

    public record AreaGravityView(UUID id, BlockPos center, GravityAreaSpec spec, int ticks) {
    }

    private record AreaSnapshot(UUID id, ResourceKey<Level> world, BlockPos center, GravityAreaSpec spec, int ticks, double gravity) {
    }

    private record AreaEdit(List<AreaSnapshot> added, List<AreaSnapshot> removed) {
    }

    private record SurfaceDistanceAnchor(ResourceKey<Level> world, Direction direction, Vec3 pos) {
    }

    private record NonNormalFallState(ResourceKey<Level> world, Vec3 down, Vec3 startPos, double previousSpeed, boolean slowed) {
    }

    private record DirectedForce(Vec3 direction, double acceleration, int ticks) {
        private DirectedForce {
            direction = normalizedDirection(direction);
            acceleration = clampGravity(acceleration);
            ticks = Math.max(0, ticks);
        }

        private DirectedForce ticked() {
            return new DirectedForce(direction, acceleration, ticks - 1);
        }

        private Vec3 vector() {
            return direction.scale(acceleration);
        }
    }

    private record DirectedEntityGravity(ResourceKey<Level> world, List<DirectedForce> forces, boolean previousNoGravity) {
        private DirectedEntityGravity {
            forces = forces == null ? List.of() : List.copyOf(forces);
        }

        private DirectedEntityGravity withAdded(DirectedForce force) {
            List<DirectedForce> nextForces = new ArrayList<>(forces.size() + 1);
            for (DirectedForce existing : forces) {
                if (existing.ticks() > 0) {
                    nextForces.add(existing);
                }
            }
            if (force.ticks() > 0) {
                nextForces.add(force);
            }
            return new DirectedEntityGravity(world, nextForces, previousNoGravity);
        }

        private DirectedEntityGravity ticked() {
            List<DirectedForce> nextForces = new ArrayList<>(forces.size());
            for (DirectedForce force : forces) {
                DirectedForce ticked = force.ticked();
                if (ticked.ticks() > 0) {
                    nextForces.add(ticked);
                }
            }
            return new DirectedEntityGravity(world, nextForces, previousNoGravity);
        }

        private boolean expired() {
            return forces.isEmpty();
        }

        private Vec3 directedForce() {
            Vec3 total = Vec3.ZERO;
            for (DirectedForce force : forces) {
                total = total.add(force.vector());
            }
            return total;
        }
    }

    private record SelfForceMotion(ResourceKey<Level> world, Vec3 direction, double acceleration, int ticks, Vec3 previousVelocity) {
        private SelfForceMotion {
            direction = normalizedDirection(direction);
            acceleration = Math.max(0.0D, acceleration);
            ticks = Math.max(0, ticks);
            previousVelocity = previousVelocity == null ? Vec3.ZERO : previousVelocity;
        }

        private SelfForceMotion ticked() {
            return new SelfForceMotion(world, direction, acceleration, ticks - 1, previousVelocity);
        }

        private SelfForceMotion withPreviousVelocity(Vec3 velocity) {
            return new SelfForceMotion(world, direction, acceleration, ticks, velocity);
        }
    }

    private record HeldBlock(GravityBlockEntity entity, Vec3 offset, double massKg, double hardness) {
    }

    private record SelectedBlock(BlockPos pos, BlockState state, double massKg, double hardness) {
    }

    private record ExtractingBlockPlan(BlockPos sourcePos, BlockState sourceState, Vec3 animationStart, BlockState animationState, Vec3 offset, Vec3 target,
                                       double massKg, double hardness, int spawnTick) {
    }

    private static final class ExtractingBlockGroup {
        private final ResourceKey<Level> world;
        private final List<HeldBlock> blocks;
        private final List<ExtractingBlockPlan> pendingBlocks;
        private final double massKg;
        private final int totalTicks;
        private final int flyTicks;
        private final double sphereRadius;
        private int age;

        private ExtractingBlockGroup(ResourceKey<Level> world, List<ExtractingBlockPlan> pendingBlocks,
                                     double massKg, int totalTicks) {
            this.world = world;
            this.blocks = new ArrayList<>();
            this.pendingBlocks = new ArrayList<>(pendingBlocks);
            this.massKg = Math.max(0.0D, massKg);
            this.totalTicks = Math.max(1, totalTicks);
            this.flyTicks = Math.max(1, this.totalTicks / 5);
            this.sphereRadius = sphereRadiusForCount(pendingBlocks.size());
        }
    }

    private static final class HeldBlockGroup {
        private final UUID id = UUID.randomUUID();
        private final ResourceKey<Level> world;
        private final List<HeldBlock> blocks;
        private final double massKg;
        private final double averageHardness;
        private final double sphereRadius;
        private int age;
        private double pitch;
        private double yaw;
        private double roll;
        private final double pitchVelocity;
        private final double yawVelocity;
        private final double rollVelocity;

        private HeldBlockGroup(ResourceKey<Level> world, List<HeldBlock> blocks, double massKg, ServerLevel serverWorld) {
            this.world = world;
            this.blocks = new ArrayList<>(blocks);
            this.massKg = Math.max(0.0D, massKg);
            this.averageHardness = averageHardness(blocks);
            this.sphereRadius = sphereRadiusForCount(blocks.size());
            this.pitchVelocity = signedAngularVelocity(serverWorld, 0.34D, 0.82D);
            this.yawVelocity = signedAngularVelocity(serverWorld, 0.42D, 1.05D);
            this.rollVelocity = signedAngularVelocity(serverWorld, 0.28D, 0.76D);
        }

        private void tickAngles() {
            this.age++;
            this.pitch += this.pitchVelocity;
            this.yaw += this.yawVelocity;
            this.roll += this.rollVelocity;
        }
    }

    private static final class ThrownBlockData {
        private final UUID groupId;
        private final UUID ownerUuid;
        private final ResourceKey<Level> world;
        private final double groupMassKg;
        private final double averageHardness;
        private final Vec3 forceDirection;
        private final double acceleration;
        private int forceTicks;

        private ThrownBlockData(UUID groupId, UUID ownerUuid, ResourceKey<Level> world, double groupMassKg, double averageHardness,
                                Vec3 forceDirection, double acceleration, int forceTicks) {
            this.groupId = groupId;
            this.ownerUuid = ownerUuid;
            this.world = world;
            this.groupMassKg = Math.max(0.0D, groupMassKg);
            this.averageHardness = Math.max(0.0D, averageHardness);
            this.forceDirection = normalizedDirection(forceDirection);
            this.acceleration = Math.max(0.0D, acceleration);
            this.forceTicks = Math.max(0, forceTicks);
        }
    }

    private GravityMagic() {
    }

    public static void initialize() {
        ServerPlayNetworking.registerGlobalReceiver(GravityPackets.AdjustGravityC2S.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayer player = context.player();
                double gravity = adjustTargetGravity(player, packet.entityId(), packet.gravity());
                player.displayClientMessage(Component.literal("\u00a7b[重力] 力=" + formatGravityMultiplier(gravity)), true);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(GravityPackets.SelectBlocksC2S.ID, (packet, context) -> {
            context.server().execute(() -> selectHeldBlocks(context.player(), packet.center()));
        });
        ServerPlayNetworking.registerGlobalReceiver(GravityPackets.DebugAreaActionC2S.ID, (packet, context) -> {
            context.server().execute(() -> handleDebugAreaAction(context.player(), packet));
        });
        ServerPlayNetworking.registerGlobalReceiver(GravityPackets.SurfaceLookC2S.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayer player = context.player();
                if (isSurfaceLogicMode(player) && hasNonNormalSurfaceGravity(player)) {
                    setSurfaceLook(player, packet.localYaw(), packet.localPitch());
                    syncSurfaceLook(player);
                }
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(GravityPackets.RequestConfigC2S.ID, (packet, context) ->
                context.server().execute(() -> syncConfigTo(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(GravityPackets.UpdateConfigC2S.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayer player = context.player();
                if (!player.hasPermissions(2) && !player.isCreative()) {
                    player.displayClientMessage(Component.literal("\u00a7c没有权限修改重力配置"), true);
                    return;
                }
                GravityConfig config = GravityConfig.fromJson(packet.json());
                GravityConfig.setInstance(config);
                for (ServerPlayer target : context.server().getPlayerList().getPlayers()) {
                    syncConfigTo(target);
                }
                player.displayClientMessage(Component.literal("\u00a7a重力配置已更新"), true);
            });
        });

        ServerTickEvents.START_SERVER_TICK.register(GravityMagic::tickNaturalLandingRecovery);

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ensureServerAreasLoaded(server);
            tickSelfForceMotions(server);
            tickSelfForceRecovery(server);
            tickNonNormalFallReset(server);
            tickPlayerGravityEnergy(server);
            tickExtractingBlockGroups(server);
            tickHeldBlockGroups(server);
            tickSelfForceImpactCooldowns();
            tickThrownDamageCooldowns();
            for (ServerLevel world : server.getAllLevels()) {
                tickAreaGravity(world);
                tickInvertedServerPlayerStates(world);
                applyEntityGravity(world);
                tickThrownBlocks(world);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.getPlayer();
            cleanupPlayerGravity(player, true);
            DirectedEntityGravity directed = ENTITY_GRAVITY.remove(player.getUUID());
            if (directed != null) {
                finishDirectedEntityGravity(player, directed);
            }
            resetInvertedPlayerState(player);
            clearSurfaceLogic(player);
        });
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
            if (entity instanceof ServerPlayer trackedPlayer
                    && SERVER_SURFACE_GRAVITY_PLAYERS.containsKey(trackedPlayer.getUUID())) {
                syncSurfaceGravityTo(trackedPlayer, player);
            }
        });
        EntityTrackingEvents.STOP_TRACKING.register((entity, player) -> {
            if (entity instanceof ServerPlayer trackedPlayer
                    && SERVER_SURFACE_GRAVITY_PLAYERS.containsKey(trackedPlayer.getUUID())) {
                syncSurfaceGravityClearTo(trackedPlayer, player);
            }
        });

        UseBlockCallback.EVENT.register(GravityMagic::useInvertedBlockSurface);
        UseEntityCallback.EVENT.register(GravityMagic::useGravityWandOnEntity);
    }

    public static void syncConfigTo(ServerPlayer player) {
        ServerPlayNetworking.send(player, new GravityPackets.ConfigS2C(GravityConfig.getInstance().toJson()));
        syncEnergyTo(player);
        syncSurfaceLogicMode(player);
        syncSurfaceGravityTo(player, player);
    }

    public static LogicMode getLogicMode(ServerPlayer player) {
        if (player == null) {
            return DEFAULT_LOGIC_MODE;
        }
        UUID uuid = player.getUUID();
        if (FORCE_LOGIC_PLAYERS.contains(uuid)) {
            return LogicMode.FORCE;
        }
        if (SURFACE_LOGIC_PLAYERS.contains(uuid)) {
            return LogicMode.SURFACE;
        }
        return DEFAULT_LOGIC_MODE;
    }

    public static LogicMode setLogicMode(ServerPlayer player, LogicMode mode) {
        if (player == null) {
            return DEFAULT_LOGIC_MODE;
        }
        if (hasBlockGroupLock(player)) {
            sendBlockGroupLockMessage(player);
            return getLogicMode(player);
        }
        LogicMode next = mode == LogicMode.SURFACE ? LogicMode.SURFACE : LogicMode.FORCE;
        if (next == LogicMode.SURFACE) {
            SURFACE_LOGIC_PLAYERS.add(player.getUUID());
            FORCE_LOGIC_PLAYERS.remove(player.getUUID());
            cleanupPlayerGravity(player, false);
        } else {
            SURFACE_LOGIC_PLAYERS.remove(player.getUUID());
            FORCE_LOGIC_PLAYERS.add(player.getUUID());
            clearSurfaceGravity(player);
        }
        syncSurfaceLogicMode(player);
        return next;
    }

    public static LogicMode toggleLogicMode(ServerPlayer player) {
        return setLogicMode(player, getLogicMode(player) == LogicMode.SURFACE ? LogicMode.FORCE : LogicMode.SURFACE);
    }

    public static boolean isSurfaceLogicMode(ServerPlayer player) {
        return getLogicMode(player) == LogicMode.SURFACE;
    }

    public static boolean isSurfaceLogicMode(Entity entity) {
        if (entity == null) {
            return false;
        }
        UUID uuid = entity.getUUID();
        if (FORCE_LOGIC_PLAYERS.contains(uuid)) {
            return false;
        }
        if (SURFACE_LOGIC_PLAYERS.contains(uuid)) {
            return true;
        }
        return entity instanceof Player && DEFAULT_LOGIC_MODE == LogicMode.SURFACE;
    }

    public static InteractionResult useActiveBlockGroup(ServerPlayer player) {
        if (player == null) {
            return InteractionResult.FAIL;
        }
        if (EXTRACTING_BLOCK_GROUPS.containsKey(player.getUUID())) {
            sendBlockGroupLockMessage(player);
            return InteractionResult.FAIL;
        }
        if (HELD_BLOCK_GROUPS.containsKey(player.getUUID())) {
            return throwHeldBlocks(player) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
        }
        return InteractionResult.PASS;
    }

    private static boolean hasBlockGroupLock(ServerPlayer player) {
        return player != null && (EXTRACTING_BLOCK_GROUPS.containsKey(player.getUUID())
                || HELD_BLOCK_GROUPS.containsKey(player.getUUID()));
    }

    private static void sendBlockGroupLockMessage(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (EXTRACTING_BLOCK_GROUPS.containsKey(player.getUUID())) {
            player.displayClientMessage(Component.literal("§c[重力] 正在汇聚方块，无法切换重力"), true);
        } else if (HELD_BLOCK_GROUPS.containsKey(player.getUUID())) {
            player.displayClientMessage(Component.literal("§c[重力] 请先扔出方块群，再进行方向切换"), true);
        }
    }

    public static Direction getSurfaceGravityDirection(Entity entity) {
        Direction direction = getStoredSurfaceGravityDirection(entity);
        if (direction == null || !isMainHandHoldingGravityWand(entity)) {
            return null;
        }
        return direction;
    }

    private static Direction getStoredSurfaceGravityDirection(Entity entity) {
        if (entity == null) {
            return null;
        }
        return surfaceGravityPlayers(entity).get(entity.getUUID());
    }

    private static Map<UUID, Direction> surfaceGravityPlayers(Entity entity) {
        return entity != null && entity.level().isClientSide()
                ? CLIENT_SURFACE_GRAVITY_PLAYERS
                : SERVER_SURFACE_GRAVITY_PLAYERS;
    }

    private static void applySurfaceGravityTransition(Entity entity, Direction direction) {
        if (entity == null || direction == null) {
            return;
        }
        surfaceGravityPlayers(entity).put(entity.getUUID(), direction);
        SurfaceGravityEngine.SurfaceState state = getSurfaceState(entity);
        if (state != null) {
            state.setDownDirection(direction);
        }
        if (!entity.level().isClientSide() && entity instanceof ServerPlayer player) {
            syncSurfaceGravity(player);
        }
    }

    public static SurfaceGravityEngine.SurfaceState getSurfaceState(Entity entity) {
        if (entity == null) {
            return null;
        }
        return surfacePlayerStates(entity).get(entity.getUUID());
    }

    public static SurfaceView getSurfaceView(Entity entity) {
        SurfaceGravityEngine.SurfaceState state = getSurfaceState(entity);
        Direction direction = getSurfaceGravityDirection(entity);
        if (state == null || direction == null) {
            return null;
        }
        return new SurfaceView(direction, state.localYaw(), state.localPitch());
    }

    public static Vec3 getSurfaceEyePos(Entity entity, float tickProgress) {
        Direction direction = getSurfaceGravityDirection(entity);
        if (direction == null) {
            return entity == null ? Vec3.ZERO : entity.getEyePosition(tickProgress);
        }
        if (direction == Direction.DOWN) {
            return entity.getEyePosition(tickProgress);
        }
        AABB currentBox = entity.getBoundingBox();
        Vec3 currentAnchor = SurfaceGravityCollision.anchorFromBox(direction, currentBox);
        Vec3 previousAnchor = new Vec3(entity.xo, entity.yo, entity.zo);
        Vec3 interpolatedAnchor = new Vec3(
                Mth.lerp(tickProgress, previousAnchor.x, currentAnchor.x),
                Mth.lerp(tickProgress, previousAnchor.y, currentAnchor.y),
                Mth.lerp(tickProgress, previousAnchor.z, currentAnchor.z)
        );
        AABB box = currentBox.move(interpolatedAnchor.subtract(currentAnchor));
        return SurfaceGravityCollision.eyePosFromBox(entity, direction, box, surfaceEyeHeight(entity, tickProgress));
    }

    public static float getSurfaceCrouchProgress(Entity entity, float tickProgress) {
        Direction direction = getSurfaceGravityDirection(entity);
        if (entity == null || direction == null || direction == Direction.DOWN) {
            return 0.0F;
        }
        SurfaceGravityEngine.SurfaceState state = getSurfaceState(entity);
        if (state == null) {
            return entity.hasPose(Pose.CROUCHING) || entity.isShiftKeyDown() ? 1.0F : 0.0F;
        }
        state.updateCrouch(entity.hasPose(Pose.CROUCHING) || entity.isShiftKeyDown(), entity.tickCount);
        return state.crouchProgress(tickProgress);
    }

    private static double surfaceEyeHeight(Entity entity, float tickProgress) {
        SurfaceGravityEngine.SurfaceState state = getSurfaceState(entity);
        if (state == null) {
            return entity.getDimensions(entity.getPose()).eyeHeight();
        }
        state.updateCrouch(entity.hasPose(Pose.CROUCHING) || entity.isShiftKeyDown(), entity.tickCount);
        float crouchProgress = state.crouchProgress(tickProgress);
        double standingEye = entity.getDimensions(Pose.STANDING).eyeHeight();
        double crouchingEye = entity.getDimensions(Pose.CROUCHING).eyeHeight();
        return Mth.lerp(crouchProgress, standingEye, crouchingEye);
    }

    public static Vec3 getSurfaceLook(Entity entity) {
        SurfaceGravityEngine.SurfaceState state = getSurfaceState(entity);
        Direction direction = getSurfaceGravityDirection(entity);
        if (direction == null) {
            return entity == null ? new Vec3(0.0D, 0.0D, 1.0D) : entity.getViewVector(1.0F);
        }
        if (state == null) {
            return SurfaceGravityBasis.look(direction, entity.getYRot(), entity.getXRot());
        }
        return SurfaceGravityBasis.look(direction, state.localYaw(), state.localPitch());
    }

    public static void setSurfaceLook(Entity entity, float localYaw, float localPitch) {
        SurfaceGravityEngine.SurfaceState state = getSurfaceState(entity);
        if (state != null) {
            state.setLook(localYaw, localPitch);
            entity.setYRot(localYaw);
            entity.setXRot(Math.clamp(localPitch, -89.0F, 89.0F));
        }
    }

    public static void setSurfaceLookSnapshot(Entity entity, float localYaw, float localPitch) {
        SurfaceGravityEngine.SurfaceState state = getSurfaceState(entity);
        if (state != null) {
            setSurfaceLook(entity, localYaw, localPitch);
            state.snapBodyYawToLook();
        }
    }

    public static void setClientSurfaceGravity(Entity entity, Direction direction) {
        setClientSurfaceGravity(entity, direction, null);
    }

    public static void setClientSurfaceGravity(Entity entity, Direction direction, Vec3 anchor) {
        if (entity == null) {
            return;
        }
        if (direction == null) {
            Direction oldDirection = CLIENT_SURFACE_GRAVITY_PLAYERS.get(entity.getUUID());
            Vec3 oldEye = oldDirection == null ? null : SurfaceGravityCollision.eyePosFromBox(entity, oldDirection, entity.getBoundingBox());
            CLIENT_SURFACE_GRAVITY_PLAYERS.remove(entity.getUUID());
            CLIENT_SURFACE_PLAYER_STATES.remove(entity.getUUID());
            entity.setNoGravity(false);
            if (oldEye != null) {
                SurfaceGravityCollision.moveKeepingEye(entity, Direction.DOWN, oldEye);
            } else {
                SurfaceGravityCollision.restoreVanillaBox(entity);
            }
        } else {
            Direction oldDirection = CLIENT_SURFACE_GRAVITY_PLAYERS.get(entity.getUUID());
            Vec3 currentEye = oldDirection == null ? entity.getEyePosition(1.0F) : SurfaceGravityCollision.eyePosFromBox(entity, oldDirection, entity.getBoundingBox());
            Vec3 currentLook = oldDirection == null ? entity.getViewVector(1.0F) : getSurfaceLook(entity);
            SurfaceGravityBasis.LocalView localView = SurfaceGravityBasis.localView(direction, currentLook);
            CLIENT_SURFACE_GRAVITY_PLAYERS.put(entity.getUUID(), direction);
            SurfaceGravityEngine.SurfaceState state = CLIENT_SURFACE_PLAYER_STATES.computeIfAbsent(
                    entity.getUUID(),
                    uuid -> new SurfaceGravityEngine.SurfaceState(direction, localView.yaw(), localView.pitch())
            );
            state.setLook(localView.yaw(), localView.pitch());
            state.setDownDirection(direction);
            if (anchor != null) {
                SurfaceGravityCollision.setAnchorAndRefreshBox(entity, direction, anchor);
            } else {
                SurfaceGravityCollision.moveKeepingEye(entity, direction, currentEye);
            }
        }
    }

    public static void setClientSurfaceLogicMode(Entity entity, boolean enabled) {
        if (entity == null) {
            return;
        }
        if (enabled) {
            SURFACE_LOGIC_PLAYERS.add(entity.getUUID());
            FORCE_LOGIC_PLAYERS.remove(entity.getUUID());
        } else {
            SURFACE_LOGIC_PLAYERS.remove(entity.getUUID());
            FORCE_LOGIC_PLAYERS.add(entity.getUUID());
            setClientSurfaceGravity(entity, null);
        }
    }



    public static LaunchMode getMode(ServerPlayer player) {
        return PLAYER_MODES.getOrDefault(player.getUUID(), LaunchMode.UP);
    }

    public static double getSelectedGravity(ServerPlayer player) {
        return clampGravityForStage(player, PLAYER_GRAVITY.getOrDefault(player.getUUID(), DEFAULT_GRAVITY));
    }

    public static double setSelectedGravity(ServerPlayer player, double gravity) {
        double clamped = clampGravityForStage(player, gravity);
        PLAYER_GRAVITY.put(player.getUUID(), clamped);
        return clamped;
    }

    public static double adjustTargetGravity(ServerPlayer player, int entityId, double gravity) {
        if (hasBlockGroupLock(player)) {
            sendBlockGroupLockMessage(player);
            if (entityId >= 0) {
                Entity entity = player.level().getEntity(entityId);
                if (entity instanceof GravityBlockEntity gravityBlock) {
                    return gravityBlock.getGravityAmount();
                }
            }
            return getSelectedGravity(player);
        }
        double clamped = clampGravityForStage(player, gravity);
        if (entityId >= 0) {
            Entity entity = player.level().getEntity(entityId);
            if (entity instanceof GravityBlockEntity gravityBlock) {
                gravityBlock.setGravityAmount(clamped);
            } else {
                setSelectedGravity(player, clamped);
            }
        } else {
            setSelectedGravity(player, clamped);
        }
        return clamped;
    }

    public static void selectHeldBlocks(ServerPlayer player, BlockPos center) {
        if (player == null || center == null || !(player.level() instanceof ServerLevel world)) {
            return;
        }
        if (!isHoldingGravityWand(player)) {
            return;
        }
        if (player.getEyePosition().distanceToSqr(center.getCenter()) > LIGHTEN_ENTITY_REACH * LIGHTEN_ENTITY_REACH) {
            player.displayClientMessage(Component.literal("\u00a7c距离 地面太远了"), true);
            return;
        }

        GravityConfig config = GravityConfig.getInstance();
        int stage = gravityStage(player);
        if (!canUseBlockGroup(stage)) {
            player.displayClientMessage(Component.literal("\u00a7c[重力] 方块汇聚需要达到阶段6"), true);
            return;
        }
        if (hasBlockGroupLock(player)) {
            sendBlockGroupLockMessage(player);
            return;
        }
        if (!canStartBlockGathering(player)) {
            player.displayClientMessage(Component.literal("§c[重力] 请到地面进行汇聚"), true);
            return;
        }
        int blockLimit = Math.min(config.getMaxPickBlocks(stage), MAX_SELECTED_BLOCKS);
        double maxHardness = config.getMaxPickHardness(stage);
        int searchRadius = selectionSearchRadius(blockLimit);
        List<SelectedBlock> candidates = new ArrayList<>();
        int radiusSq = searchRadius * searchRadius;
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        for (int y = -searchRadius; y <= searchRadius && candidates.size() < blockLimit; y++) {
            for (int x = -searchRadius; x <= searchRadius && candidates.size() < blockLimit; x++) {
                for (int z = -searchRadius; z <= searchRadius && candidates.size() < blockLimit; z++) {
                    if (x * x + y * y + z * z > radiusSq) {
                        continue;
                    }
                    mutable.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    BlockPos pos = mutable.immutable();
                    BlockState state = world.getBlockState(pos);
                    if (!canSelectBlock(world, pos, state, maxHardness)) {
                        continue;
                    }

                    double hardness = state.getDestroySpeed(world, pos);
                    candidates.add(new SelectedBlock(pos, state, hardness * 10.0D, hardness));
                }
            }
        }

        if (candidates.isEmpty()) {
            player.displayClientMessage(Component.literal("\u00a7c[重力] 没有可选择的方块"), true);
            return;
        }

        int extractTicks = config.getBlockExtractTicks(stage);
        if (!hasEnergy(player)) {
            player.displayClientMessage(Component.literal("\u00a7c[重力魔法] 没有足够的能量"), true);
            return;
        }

        cleanupPlayerGravity(player, true);
        List<Vec3> sphereOffsets = sphereOffsets(candidates.size());
        List<Integer> extractionDelays = stagedExtractionDelays(candidates.size(), extractTicks);
        double sphereRadius = sphereRadiusForCount(candidates.size());
        Vec3 anchor = heldBlockAnchor(player, sphereRadius);
        List<SelectedBlock> animationSources = animationSurfaceSources(world, center, candidates, 30);
        double totalMassKg = 0.0D;
        List<ExtractingBlockPlan> plans = new ArrayList<>(candidates.size());
        for (int i = 0; i < candidates.size(); i++) {
            SelectedBlock candidate = candidates.get(i);
            SelectedBlock animationSource = animationSources.get(i % animationSources.size());
            Vec3 offset = sphereOffsets.get(i);
            Vec3 targetPos = anchor.add(offset);
            plans.add(new ExtractingBlockPlan(candidate.pos(), candidate.state(),
                    Vec3.atCenterOf(animationSource.pos()), animationSource.state(), offset, targetPos,
                    candidate.massKg(), candidate.hardness(), extractionDelays.get(i)));
            totalMassKg += candidate.massKg();
        }

        if (plans.isEmpty()) {
            player.displayClientMessage(Component.literal("\u00a7c[重力] 无法汇聚方块群"), true);
            return;
        }

        EXTRACTING_BLOCK_GROUPS.put(player.getUUID(), new ExtractingBlockGroup(world.dimension(), plans, totalMassKg, extractTicks));
        syncExtractPose(player, extractTicks);
        applyExtractingSpeedPenalty(player);
        if (plans.size() >= blockLimit) {
            broadcastQuakeHint(player);
        }
        player.displayClientMessage(Component.literal("§e我需要专心汇聚...，这会使我无暇顾及其它"), true);
        player.displayClientMessage(Component.literal("\u00a7b[重力] 正在汇聚 " + plans.size()
                + " 个方块，阶段=" + stage
                + "，质量=" + format(totalMassKg) + "kg"), true);
    }

    public static boolean throwHeldBlocks(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel world)) {
            return false;
        }
        if (!canUseBlockGroup(gravityStage(player))) {
            clearHeldBlockGroup(player.getUUID(), true);
            player.displayClientMessage(Component.literal("\u00a7c[重力] 方块汇聚需要达到阶段6"), true);
            return false;
        }

        HeldBlockGroup group = HELD_BLOCK_GROUPS.remove(player.getUUID());
        if (group == null || group.blocks.isEmpty()) {
            return false;
        }
        if (!group.world.equals(world.dimension())) {
            for (HeldBlock held : group.blocks) {
                GravityBlockEntity block = held.entity();
                if (block != null && block.isAlive()) {
                    block.discard();
                }
            }
            return false;
        }

        Vec3 direction = normalizedDirection(player.getViewVector(1.0F));
        double force = getSelectedGravity(player);
        double initialSpeed = Math.clamp(THROW_BASE_SPEED + force * THROW_FORCE_SPEED_SCALE, THROW_BASE_SPEED, THROW_MAX_SPEED);
        Vec3 velocity = clampSpeed(player.getDeltaMovement().add(direction.scale(initialSpeed)), THROW_MAX_SPEED);
        int forceTicks = Math.min(GravityConfig.getInstance().getForceDurationTicks(), THROWN_BLOCK_LIFETIME_TICKS);
        double acceleration = force * THROW_FORCE_ACCELERATION_SCALE;
        int thrown = 0;

        for (HeldBlock held : group.blocks) {
            GravityBlockEntity block = held.entity();
            if (block == null || !block.isAlive()) {
                continue;
            }
            block.setTemporary(THROWN_BLOCK_LIFETIME_TICKS);
            block.setPlaceOrDropOnSettle(false);
            block.setMaxAgeTicks(THROWN_BLOCK_LIFETIME_TICKS);
            block.setGravityY(-DEFAULT_GRAVITY);
            block.setNoGravity(true);
            block.clearRenderGroup();
            block.setDeltaMovement(velocity);
            THROWN_BLOCKS.put(block.getUUID(), new ThrownBlockData(
                    group.id,
                    player.getUUID(),
                    world.dimension(),
                    group.massKg,
                    group.averageHardness,
                    direction,
                    acceleration,
                    forceTicks
            ));
            thrown++;
        }

        if (thrown <= 0) {
            return false;
        }
        player.displayClientMessage(Component.literal("\u00a7b[重力] 已投掷 " + thrown
                + " 个方块，质量=" + format(group.massKg) + "kg"), true);
        return true;
    }

    public static boolean applySelfGravityForce(ServerPlayer player) {
        if (player == null || !player.isAlive()) {
            return false;
        }
        if (hasBlockGroupLock(player)) {
            sendBlockGroupLockMessage(player);
            return false;
        }
        Vec3 direction = normalizedDirection(player.getViewVector(1.0F));
        if (!hasEnergy(player)) {
            player.displayClientMessage(Component.literal("\u00a7c[重力] 没有足够能量"), true);
            return false;
        }
        startSelfForceMotion(player, direction);
        return true;
    }

    private static void damageSelfForce(ServerPlayer player, Vec3 direction) {
        if (!(player.level() instanceof ServerLevel world)) {
            return;
        }
        double force = getSelectedGravity(player);
        double speed = Math.clamp(THROW_BASE_SPEED + force * THROW_FORCE_SPEED_SCALE, THROW_BASE_SPEED, THROW_MAX_SPEED);
        Vec3 projectedVelocity = clampSpeed(player.getDeltaMovement().add(normalizedDirection(direction).scale(speed)), THROW_MAX_SPEED);
        double massKg = 10.0D * SELF_FORCE_DAMAGE_REFERENCE_HARDNESS * SELF_FORCE_DAMAGE_BLOCK_COUNT;
        float damage = (float) (kineticDamage(massKg, projectedVelocity.length() * 20.0D) * SELF_FORCE_DAMAGE_REFERENCE_HARDNESS);
        if (damage > 0.05F) {
            player.hurtServer(world, world.damageSources().magic(), damage);
        }
    }

    private static boolean isHoldingGravityWand(ServerPlayer player) {
        return isMainHandHoldingGravityWand(player);
    }

    private static boolean canStartBlockGathering(ServerPlayer player) {
        if (player == null || !player.onGround() || hasNonNormalSurfaceGravity(player)) {
            return false;
        }
        UUID uuid = player.getUUID();
        return !ENTITY_GRAVITY.containsKey(uuid)
                && !SELF_FORCE_MOTIONS.containsKey(uuid)
                && !SELF_FORCE_RECOVERY_TICKS.containsKey(uuid)
                && !SERVER_INVERTED_PLAYER_STATES.containsKey(uuid)
                && !isInInvertedArea(player);
    }

    private static Vec3 heldBlockAnchor(ServerPlayer player, double sphereRadius) {
        return new Vec3(player.getX(), player.getY() + player.getBbHeight() + HELD_BLOCK_BASE_HEIGHT_OFFSET + Math.max(0.0D, sphereRadius), player.getZ());
    }

    private static List<SelectedBlock> animationSurfaceSources(ServerLevel world, BlockPos center, List<SelectedBlock> selected, int radius) {
        List<SelectedBlock> pool = new ArrayList<>(selected.size());
        Set<BlockPos> usedPositions = new HashSet<>();
        for (SelectedBlock block : selected) {
            if (isWorldLitSurface(world, block.pos(), block.state()) && usedPositions.add(block.pos())) {
                pool.add(block);
            }
        }

        List<SelectedBlock> surfaceCandidates = new ArrayList<>();
        int radiusSq = radius * radius;
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (x * x + z * z > radiusSq) {
                    continue;
                }
                int worldX = center.getX() + x;
                int worldZ = center.getZ() + z;
                int topY = world.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, worldX, worldZ) - 1;
                if (topY < world.getMinY()) {
                    continue;
                }
                mutable.set(worldX, topY, worldZ);
                BlockPos pos = mutable.immutable();
                BlockState state = world.getBlockState(pos);
                if (state.isAir() || !isWorldLitSurface(world, pos, state) || !canMove(world, pos, state)) {
                    continue;
                }
                if (!usedPositions.add(pos)) {
                    continue;
                }
                double hardness = Math.max(0.1D, state.getDestroySpeed(world, pos));
                surfaceCandidates.add(new SelectedBlock(pos, state, hardness * 10.0D, hardness));
            }
        }
        for (int i = surfaceCandidates.size() - 1; i > 0; i--) {
            int j = world.random.nextInt(i + 1);
            SelectedBlock swap = surfaceCandidates.get(i);
            surfaceCandidates.set(i, surfaceCandidates.get(j));
            surfaceCandidates.set(j, swap);
        }
        pool.addAll(surfaceCandidates);

        if (pool.isEmpty()) {
            return selected;
        }

        List<SelectedBlock> result = new ArrayList<>(selected.size());
        for (int i = 0; i < selected.size(); i++) {
            result.add(pool.get(i % pool.size()));
        }
        return result;
    }

    private static boolean isWorldLitSurface(ServerLevel world, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return false;
        }
        BlockPos above = pos.above();
        return world.canSeeSky(above) || world.getMaxLocalRawBrightness(above) >= 12;
    }

    private static double blockMassKg(ServerLevel world, BlockPos pos, BlockState state) {
        return Math.max(0.0D, state.getDestroySpeed(world, pos)) * 10.0D;
    }

    private static int gravityStage(ServerPlayer player) {
        Scoreboard scoreboard = player.getScoreboard();
        Objective objective = scoreboard.getObjective("monvhua");
        if (objective == null) {
            return 1;
        }
        var score = scoreboard.getPlayerScoreInfo(player, objective);
        int value = score == null ? 0 : score.value();
        return Math.clamp(WitchStage.fromScore(value).ordinal() + 1, 1, 7);
    }

    private static boolean canUseBlockGroup(int stage) {
        return stage >= BLOCK_GROUP_MIN_STAGE;
    }

    private static int selectionSearchRadius(int blockLimit) {
        int limit = Math.max(1, blockLimit);
        return Math.max(BLOCK_SELECT_RADIUS, Math.min(6, (int) Math.ceil(Math.cbrt(limit)) + 1));
    }

    private static boolean canSelectBlock(ServerLevel world, BlockPos pos, BlockState state, double maxHardness) {
        if (!canMove(world, pos, state)) {
            return false;
        }
        double hardness = state.getDestroySpeed(world, pos);
        return hardness <= maxHardness;
    }

    private static double averageHardness(List<HeldBlock> blocks) {
        if (blocks == null || blocks.isEmpty()) {
            return 0.0D;
        }
        double total = 0.0D;
        for (HeldBlock block : blocks) {
            total += block.hardness();
        }
        return total / blocks.size();
    }

    private static float kineticDamage(double massKg, double speedMetersPerSecond) {
        if (massKg <= 0.0D || speedMetersPerSecond <= 0.0D) {
            return 0.0F;
        }
        double energyJoules = 0.5D * massKg * speedMetersPerSecond * speedMetersPerSecond;
        double energyKilojoules = energyJoules / 1000.0D;
        double kjPerHalfHeart = GravityConfig.getInstance().damageKilojoulesPerHalfHeart;
        return (float) (energyKilojoules / Math.max(0.1D, kjPerHalfHeart));
    }

    public static boolean lightenLookedAtEntity(ServerPlayer player) {
        if (hasBlockGroupLock(player)) {
            sendBlockGroupLockMessage(player);
            return false;
        }
        if (isSurfaceLogicMode(player)) {
            player.displayClientMessage(Component.literal("§c[重力] 表面模式需要右键点击方块面"), true);
            return false;
        }
        if (player.isShiftKeyDown()) {
            return applySelfGravityForce(player);
        }
        Entity target = findLookedAtEntity(player, LIGHTEN_ENTITY_REACH);
        return target != null && lightenEntity(player, target);
    }

    public static boolean lightenEntity(ServerPlayer player, Entity entity) {
        return lightenEntity(player, entity, player.getViewVector(1.0F));
    }

    public static boolean lightenEntity(ServerPlayer player, Entity entity, Vec3 direction) {
        if (player == null || entity == null || !entity.isAlive()) {
            return false;
        }
        if (hasBlockGroupLock(player)) {
            sendBlockGroupLockMessage(player);
            return false;
        }

        double gravity = getSelectedGravity(player);
        Vec3 normalizedDirection = normalizedDirection(direction);
        Vec3 netForce = previewComposedForce(entity, normalizedDirection, gravity);
        int ticks = GravityConfig.getInstance().getForceDurationTicks();
        setDirectedEntityGravity(entity, normalizedDirection, gravity, ticks);
        player.displayClientMessage(Component.literal("\u00a7b[重力] 施力目标 -> " + entity.getName().getString()
                + " 力=" + formatGravityMultiplier(gravity)
                + " 合力=" + formatGravityMultiplier(netForce.length())
                + " 持续=" + ticks + "游戏刻"), true);
        return true;
    }

    public static Vec3 appliedForce(Vec3 direction, double acceleration) {
        return normalizedDirection(direction).scale(clampGravity(acceleration));
    }

    public static Vec3 previewComposedForce(Entity target, Vec3 direction, double acceleration) {
        if (target == null) {
            return appliedForce(direction, acceleration);
        }
        DirectedEntityGravity directed = ENTITY_GRAVITY.get(target.getUUID());
        if (directed != null && !directed.world().equals(target.level().dimension())) {
            directed = null;
        }
        Vec3 existing = directed == null ? Vec3.ZERO : directed.directedForce();
        boolean previousNoGravity = directed == null ? target.isNoGravity() : directed.previousNoGravity();
        return existing.add(appliedForce(direction, acceleration)).add(worldGravityForce(target, previousNoGravity));
    }

    public static double previewComposedForceMagnitude(Entity target, Vec3 direction, double acceleration) {
        return previewComposedForce(target, direction, acceleration).length();
    }

    private static void setDirectedEntityGravity(Entity entity, Vec3 direction, double acceleration, int ticks) {
        DirectedForce force = new DirectedForce(direction, acceleration, ticks);
        DirectedEntityGravity previous = ENTITY_GRAVITY.get(entity.getUUID());
        boolean previousNoGravity = previous == null ? entity.isNoGravity() : previous.previousNoGravity();
        DirectedEntityGravity next = previous != null && previous.world().equals(entity.level().dimension())
                ? previous.withAdded(force)
                : new DirectedEntityGravity(entity.level().dimension(), List.of(force), previousNoGravity);
        ENTITY_GRAVITY.put(entity.getUUID(), next);
        entity.setNoGravity(true);
        if (entity instanceof GravityBlockEntity gravityBlock) {
            gravityBlock.setGravityY(0.0D);
        }
        syncDirectedEntityGravity(entity, force.direction(), force.acceleration(), force.ticks());
    }

    public static void setClientDirectedEntityGravity(Entity entity, Vec3 direction, double acceleration, int ticks) {
        if (entity == null || entity.level() == null) {
            return;
        }
        if (ticks <= 0) {
            DirectedEntityGravity removed = ENTITY_GRAVITY.remove(entity.getUUID());
            if (removed != null) {
                finishDirectedEntityGravity(entity, removed);
            }
            CLIENT_DIRECTED_RECOVERY_TICKS.put(entity.getUUID(), 20);
            CLIENT_INVERTED_PLAYER_STATES.remove(entity.getUUID());
            entity.setNoGravity(false);
            Vec3 velocity = entity.getDeltaMovement();
            double recoveryY = Math.clamp(velocity.y, -0.08D, -0.04D);
            if (Math.abs(recoveryY - velocity.y) > 1.0E-5D) {
                entity.setDeltaMovement(velocity.x * 0.35D, recoveryY, velocity.z * 0.35D);
            }
            return;
        }
        CLIENT_DIRECTED_RECOVERY_TICKS.remove(entity.getUUID());
        DirectedEntityGravity previous = ENTITY_GRAVITY.get(entity.getUUID());
        boolean previousNoGravity = previous == null ? entity.isNoGravity() : previous.previousNoGravity();
        DirectedForce force = new DirectedForce(direction, acceleration, ticks);
        DirectedEntityGravity next = previous != null && previous.world().equals(entity.level().dimension())
                ? previous.withAdded(force)
                : new DirectedEntityGravity(entity.level().dimension(), List.of(force), previousNoGravity);
        ENTITY_GRAVITY.put(entity.getUUID(), next);
        entity.setNoGravity(true);
    }

    private static void syncDirectedEntityGravity(Entity entity, Vec3 direction, double acceleration, int ticks) {
        if (entity instanceof ServerPlayer player) {
            ServerPlayNetworking.send(player, new GravityPackets.EntityGravityS2C(
                    entity.getId(), ticks, acceleration, direction.x, direction.y, direction.z));
        }
    }

    private static void syncClearDirectedEntityGravity(Entity entity) {
        if (entity instanceof ServerPlayer player) {
            ServerPlayNetworking.send(player, new GravityPackets.EntityGravityS2C(
                    entity.getId(), 0, 0.0D, 0.0D, 0.0D, 0.0D));
        }
    }

    private static Vec3 normalizedDirection(Vec3 direction) {
        return direction == null || direction.lengthSqr() < 1.0E-6D
                ? new Vec3(0.0D, -1.0D, 0.0D)
                : direction.normalize();
    }

    private static Vec3 clampSpeed(Vec3 velocity, double maxSpeed) {
        double lengthSq = velocity.lengthSqr();
        double maxSq = maxSpeed * maxSpeed;
        if (lengthSq <= maxSq || lengthSq < 1.0E-8D) {
            return velocity;
        }
        return velocity.scale(maxSpeed / Math.sqrt(lengthSq));
    }

    private static double signedAngularVelocity(ServerLevel world, double min, double max) {
        double speed = min + world.random.nextDouble() * Math.max(0.0D, max - min);
        return world.random.nextBoolean() ? speed : -speed;
    }

    private static List<Vec3> sphereOffsets(int count) {
        List<Vec3> offsets = new ArrayList<>(Math.max(0, count));
        if (count <= 0) {
            return offsets;
        }
        if (count == 1) {
            offsets.add(Vec3.ZERO);
            return offsets;
        }

        double sphereRadius = sphereRadiusForCount(count);
        double goldenAngle = Math.PI * (3.0D - Math.sqrt(5.0D));
        for (int i = 0; i < count; i++) {
            double t = (i + 0.5D) / count;
            double y = 1.0D - 2.0D * t;
            double horizontal = Math.sqrt(Math.max(0.0D, 1.0D - y * y));
            double theta = i * goldenAngle;
            double radius = sphereRadius * Math.cbrt(t);
            offsets.add(new Vec3(
                    Math.cos(theta) * horizontal * radius,
                    y * radius,
                    Math.sin(theta) * horizontal * radius
            ));
        }
        return offsets;
    }

    private static double sphereRadiusForCount(int count) {
        return Math.max(1.0D, Math.cbrt(Math.max(1, count) * 0.75D / Math.PI));
    }

    private static Vec3 rotateOffset(Vec3 offset, double pitchDegrees, double yawDegrees, double rollDegrees) {
        double x = offset.x;
        double y = offset.y;
        double z = offset.z;

        double pitch = Math.toRadians(pitchDegrees);
        double pitchCos = Math.cos(pitch);
        double pitchSin = Math.sin(pitch);
        double yAfterPitch = y * pitchCos - z * pitchSin;
        double zAfterPitch = y * pitchSin + z * pitchCos;
        y = yAfterPitch;
        z = zAfterPitch;

        double yaw = Math.toRadians(yawDegrees);
        double yawCos = Math.cos(yaw);
        double yawSin = Math.sin(yaw);
        double xAfterYaw = x * yawCos + z * yawSin;
        double zAfterYaw = -x * yawSin + z * yawCos;
        x = xAfterYaw;
        z = zAfterYaw;

        double roll = Math.toRadians(rollDegrees);
        double rollCos = Math.cos(roll);
        double rollSin = Math.sin(roll);
        double xAfterRoll = x * rollCos - y * rollSin;
        double yAfterRoll = x * rollSin + y * rollCos;
        return new Vec3(xAfterRoll, yAfterRoll, z);
    }

    private static Vec3 composedForce(Entity entity, DirectedEntityGravity directed) {
        if (directed == null) {
            return Vec3.ZERO;
        }
        return directed.directedForce().add(worldGravityForce(entity, directed.previousNoGravity()));
    }

    private static Vec3 worldGravityForce(Entity entity, boolean previousNoGravity) {
        if (entity == null || previousNoGravity) {
            return Vec3.ZERO;
        }
        if (!shouldIgnoreInvertedPull(entity)) {
            double inverted = getInvertedAreaGravity(entity);
            if (inverted > 0.0D) {
                return new Vec3(0.0D, inverted, 0.0D);
            }
        }
        return new Vec3(0.0D, -NORMAL_WORLD_GRAVITY, 0.0D);
    }

    private static Vec3 clampHorizontal(Vec3 velocity, double maxHorizontal) {
        double horizontalSq = velocity.x * velocity.x + velocity.z * velocity.z;
        double maxSq = maxHorizontal * maxHorizontal;
        if (horizontalSq <= maxSq || horizontalSq < 1.0E-8D) {
            return velocity;
        }
        double scale = maxHorizontal / Math.sqrt(horizontalSq);
        return new Vec3(velocity.x * scale, velocity.y, velocity.z * scale);
    }

    private static Vec3 applyGroundFriction(Entity entity, Vec3 velocity) {
        if (entity == null || !entity.onGround()) {
            return velocity;
        }
        double horizontalSq = velocity.x * velocity.x + velocity.z * velocity.z;
        if (horizontalSq < 1.0E-8D) {
            return new Vec3(0.0D, velocity.y, 0.0D);
        }

        double horizontal = Math.sqrt(horizontalSq);
        double stopDistance = groundStopDistance(entity);
        double nextHorizontal = horizontal * Math.max(0.0D, 1.0D - horizontal / stopDistance);
        double scale = nextHorizontal / horizontal;
        return new Vec3(velocity.x * scale, velocity.y, velocity.z * scale);
    }

    private static double groundStopDistance(Entity entity) {
        BlockPos pos = BlockPos.containing(entity.getX(), entity.getBoundingBox().minY - 0.05D, entity.getZ());
        BlockState state = entity.level().getBlockState(pos);
        if (state.isAir()) {
            state = entity.level().getBlockState(pos.below());
        }
        if (isGrassFrictionBlock(state)) {
            return DIRECTED_GRASS_STOP_DISTANCE;
        }
        if (isStoneFrictionBlock(state)) {
            return DIRECTED_STONE_STOP_DISTANCE;
        }
        return DIRECTED_DEFAULT_STOP_DISTANCE;
    }

    private static boolean isGrassFrictionBlock(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.PODZOL)
                || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.MOSS_BLOCK);
    }

    private static boolean isStoneFrictionBlock(BlockState state) {
        return state.is(Blocks.STONE)
                || state.is(Blocks.SMOOTH_STONE)
                || state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.MOSSY_COBBLESTONE)
                || state.is(Blocks.STONE_BRICKS)
                || state.is(Blocks.CRACKED_STONE_BRICKS)
                || state.is(Blocks.MOSSY_STONE_BRICKS)
                || state.is(Blocks.CHISELED_STONE_BRICKS)
                || state.is(Blocks.GRANITE)
                || state.is(Blocks.POLISHED_GRANITE)
                || state.is(Blocks.DIORITE)
                || state.is(Blocks.POLISHED_DIORITE)
                || state.is(Blocks.ANDESITE)
                || state.is(Blocks.POLISHED_ANDESITE)
                || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.COBBLED_DEEPSLATE)
                || state.is(Blocks.POLISHED_DEEPSLATE)
                || state.is(Blocks.DEEPSLATE_BRICKS)
                || state.is(Blocks.CRACKED_DEEPSLATE_BRICKS)
                || state.is(Blocks.DEEPSLATE_TILES)
                || state.is(Blocks.CRACKED_DEEPSLATE_TILES)
                || state.is(Blocks.TUFF)
                || state.is(Blocks.POLISHED_TUFF)
                || state.is(Blocks.TUFF_BRICKS)
                || state.is(Blocks.CALCITE)
                || state.is(Blocks.GRAVEL);
    }

    private static void finishDirectedEntityGravity(Entity entity, DirectedEntityGravity directed) {
        entity.setNoGravity(directed.previousNoGravity());
        entity.fallDistance = 0.0F;
        if (entity instanceof ServerPlayer player) {
            if (!directed.previousNoGravity()) {
                beginSelfForceRecovery(player);
            }
        }
        syncClearDirectedEntityGravity(entity);
    }

    private static InteractionResult useGravityWandOnEntity(Player player, Level world, InteractionHand hand, Entity entity, net.minecraft.world.phys.EntityHitResult hitResult) {
        if (hand != InteractionHand.MAIN_HAND || player.getMainHandItem().getItem() != GravityItems.GRAVITY_WAND) {
            return InteractionResult.PASS;
        }
        if (world.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            InteractionResult blockGroupResult = useActiveBlockGroup(serverPlayer);
            if (blockGroupResult != InteractionResult.PASS) {
                return blockGroupResult;
            }
            if (isSurfaceLogicMode(serverPlayer)) {
                if (serverPlayer.isShiftKeyDown()) {
                    clearSurfaceGravity(serverPlayer);
                    return InteractionResult.SUCCESS_SERVER;
                }
                serverPlayer.displayClientMessage(Component.literal("§c[重力] 表面模式只能选择方块面，不能选择实体"), true);
                return InteractionResult.FAIL;
            }
            if (serverPlayer.isShiftKeyDown()) {
                return applySelfGravityForce(serverPlayer) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
            }
            if (throwHeldBlocks(serverPlayer)) {
                return InteractionResult.SUCCESS_SERVER;
            }
            serverPlayer.displayClientMessage(Component.literal("\u00a7c[重力] 请先按住控制键并用鼠标中键选中方块"), true);
        }
        return InteractionResult.FAIL;
    }

    public static InteractionResult useGravityWand(ServerPlayer player, BlockHitResult hit) {
        if (player == null) {
            return InteractionResult.FAIL;
        }
        if (!isMainHandHoldingGravityWand(player)) {
            return InteractionResult.PASS;
        }
        InteractionResult blockGroupResult = useActiveBlockGroup(player);
        if (blockGroupResult != InteractionResult.PASS) {
            return blockGroupResult;
        }
        if (!isSurfaceLogicMode(player)) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            clearSurfaceGravity(player);
            player.displayClientMessage(Component.literal("§b[重力] 已清除表面重力"), true);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (hit == null || hit.getType() == HitResult.Type.MISS) {
            player.displayClientMessage(Component.literal("§c[重力] 请右键点击方块面来选择表面"), true);
            return InteractionResult.FAIL;
        }

        Direction gravityDirection = hit.getDirection().getOpposite();
        if (gravityDirection == Direction.DOWN) {
            clearSurfaceGravity(player);
            player.displayClientMessage(Component.literal("\u00A7b[重力] 已回到正常重力"), true);
            return InteractionResult.SUCCESS_SERVER;
        }
        Direction oldDirection = SERVER_SURFACE_GRAVITY_PLAYERS.get(player.getUUID());
        Vec3 currentEye = oldDirection == null ? player.getEyePosition() : SurfaceGravityCollision.eyePosFromBox(player, oldDirection, player.getBoundingBox());
        Vec3 currentLook = oldDirection == null ? player.getViewVector(1.0F) : getSurfaceLook(player);
        SurfaceGravityBasis.LocalView localView = SurfaceGravityBasis.localView(gravityDirection, currentLook);
        SERVER_SURFACE_GRAVITY_PLAYERS.put(player.getUUID(), gravityDirection);
        SurfaceGravityEngine.SurfaceState surfaceState = surfacePlayerStates(player)
                .computeIfAbsent(player.getUUID(), uuid -> new SurfaceGravityEngine.SurfaceState(gravityDirection, localView.yaw(), localView.pitch()));
        surfaceState.setLook(localView.yaw(), localView.pitch());
        surfaceState.setDownDirection(gravityDirection);
        player.setNoGravity(true);
        player.fallDistance = 0.0F;
        SurfaceGravityCollision.moveKeepingEyeOnSurface(player, gravityDirection, currentEye, hit.getLocation());
        syncSurfaceGravity(player);
        player.displayClientMessage(Component.literal("§b[重力] 表面重力方向 -> " + directionName(gravityDirection)), true);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static void clearSurfaceLogic(ServerPlayer player) {
        if (player == null) {
            return;
        }
        SURFACE_LOGIC_PLAYERS.remove(player.getUUID());
        FORCE_LOGIC_PLAYERS.remove(player.getUUID());
        clearSurfaceGravity(player);
    }

    public static void clearSurfaceGravity(ServerPlayer player) {
        if (player == null) {
            return;
        }
        NON_NORMAL_FALL_STATES.remove(player.getUUID());
        SURFACE_DISTANCE_ANCHORS.remove(player.getUUID());
        Direction oldDirection = SERVER_SURFACE_GRAVITY_PLAYERS.get(player.getUUID());
        Vec3 oldEye = oldDirection == null ? null : SurfaceGravityCollision.eyePosFromBox(player, oldDirection, player.getBoundingBox());
        SERVER_SURFACE_GRAVITY_PLAYERS.remove(player.getUUID());
        SERVER_SURFACE_PLAYER_STATES.remove(player.getUUID());
        player.setNoGravity(false);
        player.fallDistance = 0.0F;
        if (oldEye != null) {
            SurfaceGravityCollision.moveKeepingEye(player, Direction.DOWN, oldEye);
        } else {
            SurfaceGravityCollision.restoreVanillaBox(player);
        }
        syncSurfaceGravity(player);
    }

    private static void syncSurfaceLogicMode(ServerPlayer player) {
        if (player != null) {
            ServerPlayNetworking.send(player, new GravityPackets.LogicModeS2C(isSurfaceLogicMode(player)));
        }
    }

    private static void syncSurfaceGravity(ServerPlayer player) {
        if (player == null) {
            return;
        }
        GravityPackets.SurfaceGravityS2C packet = surfaceGravityPacket(player);
        ServerPlayNetworking.send(player, packet);
        for (ServerPlayer target : PlayerLookup.tracking(player)) {
            ServerPlayNetworking.send(target, packet);
        }
    }

    private static void syncSurfaceGravityTo(ServerPlayer player, ServerPlayer target) {
        if (player == null || target == null) {
            return;
        }
        ServerPlayNetworking.send(target, surfaceGravityPacket(player));
    }

    private static void syncSurfaceGravityClearTo(ServerPlayer player, ServerPlayer target) {
        if (player == null || target == null) {
            return;
        }
        Vec3 anchor = player.position();
        ServerPlayNetworking.send(target, new GravityPackets.SurfaceGravityS2C(
                player.getId(),
                -1,
                anchor.x,
                anchor.y,
                anchor.z,
                player.getYRot(),
                player.getXRot()
        ));
    }

    private static GravityPackets.SurfaceGravityS2C surfaceGravityPacket(ServerPlayer player) {
        Direction direction = SERVER_SURFACE_GRAVITY_PLAYERS.get(player.getUUID());
        SurfaceGravityEngine.SurfaceState state = SERVER_SURFACE_PLAYER_STATES.get(player.getUUID());
        Vec3 anchor = player.position();
        return new GravityPackets.SurfaceGravityS2C(
                player.getId(),
                direction == null ? -1 : direction.ordinal(),
                anchor.x,
                anchor.y,
                anchor.z,
                state == null ? player.getYRot() : state.localYaw(),
                state == null ? player.getXRot() : state.localPitch()
        );
    }

    private static void syncSurfaceLook(ServerPlayer player) {
        if (player == null) {
            return;
        }
        Direction direction = SERVER_SURFACE_GRAVITY_PLAYERS.get(player.getUUID());
        SurfaceGravityEngine.SurfaceState state = SERVER_SURFACE_PLAYER_STATES.get(player.getUUID());
        if (direction == null || state == null) {
            return;
        }
        GravityPackets.SurfaceLookS2C packet = new GravityPackets.SurfaceLookS2C(
                player.getId(),
                state.localYaw(),
                state.localPitch()
        );
        for (ServerPlayer target : PlayerLookup.tracking(player)) {
            ServerPlayNetworking.send(target, packet);
        }
    }

    private static Entity findLookedAtEntity(ServerPlayer player, double reach) {
        ServerLevel world = player.level();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getViewVector(1.0F).scale(reach));
        double maxDistanceSq = reach * reach;

        BlockHitResult blockHit = world.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                player
        ));
        if (blockHit.getType() != HitResult.Type.MISS) {
            maxDistanceSq = start.distanceToSqr(blockHit.getLocation());
        }

        Vec3 ray = end.subtract(start);
        AABB searchBox = player.getBoundingBox().expandTowards(ray).inflate(1.0D);
        Entity nearest = null;
        double nearestDistanceSq = maxDistanceSq;
        for (Entity entity : world.getEntities(player, searchBox, entity -> entity.isAlive() && entity.isPickable())) {
            AABB box = entity.getBoundingBox().inflate(0.35D);
            java.util.Optional<Vec3> hit = box.clip(start, end);
            if (hit.isEmpty()) {
                continue;
            }
            double distanceSq = start.distanceToSqr(hit.get());
            if (distanceSq < nearestDistanceSq) {
                nearest = entity;
                nearestDistanceSq = distanceSq;
            }
        }
        return nearest;
    }

    public static int launch(ServerLevel world, ServerPlayer player, BlockPos origin, boolean group) {
        if (group) {
            return activateAreaGravity(world, player, origin);
        }

        LaunchMode mode = getMode(player);
        Vec3 velocity = velocityFor(player, mode);
        double gravity = getSelectedGravity(player);
        int launched = 0;

        if (launchOne(world, origin, velocity, -gravity, 0.0D)) {
            launched = 1;
        }

        if (launched > 0) {
            player.displayClientMessage(Component.literal("\u00a7b[重力] 已发射 " + launched + " 个方块，模式="
                    + displayName(mode) + "，力=" + formatGravityMultiplier(gravity)), true);
        } else {
            player.displayClientMessage(Component.literal("\u00a7c[重力] 无可挪动方块"), true);
        }
        return launched;
    }

    public static int activateAreaGravity(ServerLevel world, ServerPlayer player, BlockPos origin) {
        double gravity = getSelectedGravity(player);
        addAreaGravity(world, origin, AREA_RADIUS, DEFAULT_AREA_HEIGHT, AREA_DURATION_TICKS, gravity);
        player.displayClientMessage(Component.literal("\u00a7b[重力] 已创建反转行走区域，半径=" + AREA_RADIUS
                + " 高度=" + DEFAULT_AREA_HEIGHT + " 持续=" + AREA_DURATION_TICKS + "游戏刻"), true);
        return 1;
    }

    public static int addAreaGravity(ServerLevel world, BlockPos center, int radius, int ticks, double gravity) {
        return addAreaGravity(world, center, radius, DEFAULT_AREA_HEIGHT, ticks, gravity);
    }

    public static int addAreaGravity(ServerLevel world, BlockPos center, int radius, int height, int ticks, double gravity) {
        return addAreaGravity(world, center, GravityAreaSpec.legacy(radius, height), ticks, gravity);
    }

    public static int addAreaGravity(ServerLevel world, BlockPos center, GravityAreaSpec spec, int ticks, double gravity) {
        ensureServerAreasLoaded(world.getServer());
        AreaGravityField field = new AreaGravityField(UUID.randomUUID(), world.dimension(), center.immutable(), spec, ticks, gravity, false);
        AREA_FIELDS.add(field);
        broadcastAreaGravity(world, field);
        saveServerAreas(world.getServer());
        return 1;
    }

    private static void handleDebugAreaAction(ServerPlayer player, GravityPackets.DebugAreaActionC2S packet) {
        if (player == null || !(player.level() instanceof ServerLevel world) || !canUseDebugStick(player)) {
            return;
        }

        GravityAreaSpec spec = new GravityAreaSpec(
                GravityAreaSpec.Shape.byId(packet.shape()),
                GravityAreaSpec.Half.byId(packet.half()),
                packet.sizeX(),
                packet.sizeY(),
                packet.sizeZ()
        );
        int ticks = packet.ticks() == 0 ? INFINITE_AREA_TICKS : packet.ticks();
        double gravity = clampGravity(packet.gravity());

        switch (packet.action()) {
            case 0 -> placeDebugArea(player, world, packet.center(), spec, ticks, gravity);
            case 1 -> moveNearestDebugArea(player, world, packet.center());
            case 2 -> deleteDebugAreas(player, world, packet.center(), spec);
            case 3 -> undoDebugAreaEdit(player, world);
            case 4 -> redoDebugAreaEdit(player, world);
            default -> {
            }
        }
    }

    private static boolean canUseDebugStick(ServerPlayer player) {
        return player.isCreative() || player.hasPermissions(2);
    }

    private static void placeDebugArea(ServerPlayer player, ServerLevel world, BlockPos center, GravityAreaSpec spec, int ticks, double gravity) {
        ensureServerAreasLoaded(world.getServer());
        AreaGravityField field = new AreaGravityField(UUID.randomUUID(), world.dimension(), center.immutable(), spec, ticks, gravity, false);
        AREA_FIELDS.add(field);
        broadcastAreaGravity(world, field);
        saveServerAreas(world.getServer());
        pushDebugEdit(player, new AreaEdit(List.of(snapshot(field)), List.of()));
        player.displayClientMessage(Component.literal("\u00a7e[重力调试] 已放置 " + describeSpec(spec) + " 于 " + center.toShortString()), true);
    }

    private static void moveNearestDebugArea(ServerPlayer player, ServerLevel world, BlockPos center) {
        ensureServerAreasLoaded(world.getServer());
        AreaGravityField field = nearestArea(world, player.position());
        if (field == null) {
            player.displayClientMessage(Component.literal("\u00a7c[重力调试] 没有可移动的区域"), true);
            return;
        }

        AreaSnapshot removed = snapshot(field);
        AREA_FIELDS.remove(field);
        broadcastClearAreaGravity(world, field, false);
        AreaGravityField moved = new AreaGravityField(UUID.randomUUID(), field.world, center.immutable(), field.spec, field.ticks, field.gravity, false);
        AREA_FIELDS.add(moved);
        broadcastAreaGravity(world, moved);
        saveServerAreas(world.getServer());
        pushDebugEdit(player, new AreaEdit(List.of(snapshot(moved)), List.of(removed)));
        player.displayClientMessage(Component.literal("\u00a7e[重力调试] 已移动最近的区域"), true);
    }

    private static void deleteDebugAreas(ServerPlayer player, ServerLevel world, BlockPos center, GravityAreaSpec spec) {
        ensureServerAreasLoaded(world.getServer());
        List<AreaSnapshot> removed = new java.util.ArrayList<>();
        GravityAreaSpec.Bounds selection = spec.bounds(center);
        for (AreaGravityField field : AREA_FIELDS) {
            if (field.clientSynced || !field.world.equals(world.dimension())) {
                continue;
            }
            GravityAreaSpec.Bounds bounds = field.spec.bounds(field.center);
            if (intersects(selection, bounds)) {
                removed.add(snapshot(field));
                AREA_FIELDS.remove(field);
                broadcastClearAreaGravity(world, field, false);
            }
        }

        if (removed.isEmpty()) {
            player.displayClientMessage(Component.literal("\u00a7c[重力调试] 选区内没有区域"), true);
            return;
        }

        saveServerAreas(world.getServer());
        pushDebugEdit(player, new AreaEdit(List.of(), removed));
        player.displayClientMessage(Component.literal("\u00a7e[重力调试] 已删除 " + removed.size() + " 个区域"), true);
    }

    private static void undoDebugAreaEdit(ServerPlayer player, ServerLevel world) {
        AreaEdit edit = popEdit(DEBUG_UNDO, player.getUUID());
        if (edit == null) {
            player.displayClientMessage(Component.literal("\u00a7c[重力调试] 没有可撤销的操作"), true);
            return;
        }
        applyInverseEdit(world, edit);
        pushEdit(DEBUG_REDO, player.getUUID(), edit);
        player.displayClientMessage(Component.literal("\u00a7e[重力调试] 已撤销"), true);
    }

    private static void redoDebugAreaEdit(ServerPlayer player, ServerLevel world) {
        AreaEdit edit = popEdit(DEBUG_REDO, player.getUUID());
        if (edit == null) {
            player.displayClientMessage(Component.literal("\u00a7c[重力调试] 没有可重做的操作"), true);
            return;
        }
        applyEdit(world, edit);
        pushEdit(DEBUG_UNDO, player.getUUID(), edit);
        player.displayClientMessage(Component.literal("\u00a7e[重力调试] 已重做"), true);
    }

    private static void pushDebugEdit(ServerPlayer player, AreaEdit edit) {
        pushEdit(DEBUG_UNDO, player.getUUID(), edit);
        DEBUG_REDO.computeIfAbsent(player.getUUID(), ignored -> new java.util.ArrayDeque<>()).clear();
    }

    private static void pushEdit(Map<UUID, java.util.ArrayDeque<AreaEdit>> edits, UUID playerId, AreaEdit edit) {
        java.util.ArrayDeque<AreaEdit> stack = edits.computeIfAbsent(playerId, ignored -> new java.util.ArrayDeque<>());
        stack.push(edit);
        while (stack.size() > 64) {
            stack.removeLast();
        }
    }

    private static AreaEdit popEdit(Map<UUID, java.util.ArrayDeque<AreaEdit>> edits, UUID playerId) {
        java.util.ArrayDeque<AreaEdit> stack = edits.get(playerId);
        return stack == null || stack.isEmpty() ? null : stack.pop();
    }

    private static void applyEdit(ServerLevel world, AreaEdit edit) {
        for (AreaSnapshot snapshot : edit.removed()) {
            removeSnapshot(world, snapshot);
        }
        for (AreaSnapshot snapshot : edit.added()) {
            restoreSnapshot(world, snapshot);
        }
        saveServerAreas(world.getServer());
    }

    private static void applyInverseEdit(ServerLevel world, AreaEdit edit) {
        for (AreaSnapshot snapshot : edit.added()) {
            removeSnapshot(world, snapshot);
        }
        for (AreaSnapshot snapshot : edit.removed()) {
            restoreSnapshot(world, snapshot);
        }
        saveServerAreas(world.getServer());
    }

    private static void removeSnapshot(ServerLevel world, AreaSnapshot snapshot) {
        for (AreaGravityField field : AREA_FIELDS) {
            if (!field.clientSynced && field.id.equals(snapshot.id())) {
                AREA_FIELDS.remove(field);
                if (field.world.equals(world.dimension())) {
                    broadcastClearAreaGravity(world, field, false);
                }
                return;
            }
        }
    }

    private static void restoreSnapshot(ServerLevel world, AreaSnapshot snapshot) {
        AreaGravityField field = new AreaGravityField(snapshot.id(), snapshot.world(), snapshot.center(), snapshot.spec(), snapshot.ticks(), snapshot.gravity(), false);
        AREA_FIELDS.add(field);
        if (field.world.equals(world.dimension())) {
            broadcastAreaGravity(world, field);
        }
    }

    private static AreaGravityField nearestArea(ServerLevel world, Vec3 pos) {
        AreaGravityField nearest = null;
        double nearestDistanceSq = Double.MAX_VALUE;
        for (AreaGravityField field : AREA_FIELDS) {
            if (field.clientSynced || !field.world.equals(world.dimension())) {
                continue;
            }
            double distanceSq = field.center.getCenter().distanceToSqr(pos);
            if (distanceSq < nearestDistanceSq) {
                nearest = field;
                nearestDistanceSq = distanceSq;
            }
        }
        return nearest;
    }

    private static AreaSnapshot snapshot(AreaGravityField field) {
        return new AreaSnapshot(field.id, field.world, field.center, field.spec, field.ticks, field.gravity);
    }

    private static boolean intersects(GravityAreaSpec.Bounds a, GravityAreaSpec.Bounds b) {
        return a.minX() <= b.maxX() && a.maxX() >= b.minX()
                && a.minY() <= b.maxY() && a.maxY() >= b.minY()
                && a.minZ() <= b.maxZ() && a.maxZ() >= b.minZ();
    }

    public static int clearNearestAreaGravity(ServerLevel world, Vec3 pos) {
        AreaGravityField nearest = nearestArea(world, pos);
        if (nearest == null) {
            return 0;
        }

        AREA_FIELDS.remove(nearest);
        broadcastClearAreaGravity(world, nearest, false);
        resetInvertedPlayersOutsideAreas(world);
        saveServerAreas(world.getServer());
        return 1;
    }

    public static int clearAllAreaGravity(ServerLevel world) {
        int removed = 0;
        for (AreaGravityField field : AREA_FIELDS) {
            if (!field.clientSynced && field.world.equals(world.dimension()) && AREA_FIELDS.remove(field)) {
                removed++;
            }
        }
        if (removed > 0) {
            broadcastClearAllAreaGravity(world);
            resetInvertedPlayersOutsideAreas(world);
            saveServerAreas(world.getServer());
        }
        return removed;
    }

    public static void syncAreaGravityTo(ServerPlayer player) {
        ensureServerAreasLoaded(player.getServer());
        for (AreaGravityField field : AREA_FIELDS) {
            if (!field.clientSynced && field.world.equals(player.level().dimension())) {
                ServerPlayNetworking.send(player, areaPacket(field));
            }
        }
    }

    public static boolean canCropSurviveInverted(BlockState cropState, BlockGetter world, BlockPos cropPos) {
        if (!(world instanceof Level realWorld)) {
            return false;
        }
        return isInInvertedArea(realWorld.dimension(), Vec3.atCenterOf(cropPos))
                && world.getBlockState(cropPos.above()).is(Blocks.FARMLAND);
    }

    private static InteractionResult useInvertedBlockSurface(Player player, Level world, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        if (!isInInvertedArea(world.dimension(), hit.getLocation())) {
            return InteractionResult.PASS;
        }

        InteractionResult tallPlantResult = placeInvertedTallPlant(player, world, hand, hit);
        if (tallPlantResult.consumesAction()) {
            return tallPlantResult;
        }

        InteractionResult doorResult = placeInvertedCeilingDoor(player, world, hand, hit);
        if (doorResult.consumesAction()) {
            return doorResult;
        }

        if (hit.getDirection() != Direction.DOWN) {
            return InteractionResult.PASS;
        }

        BlockPos farmlandPos = hit.getBlockPos();
        if (!world.getBlockState(farmlandPos).is(Blocks.FARMLAND)) {
            return InteractionResult.PASS;
        }

        BlockState crop = cropForSeed(player.getItemInHand(hand));
        if (crop == null) {
            return InteractionResult.PASS;
        }

        BlockPos cropPos = farmlandPos.below();
        if (!world.getBlockState(cropPos).isAir()) {
            return InteractionResult.PASS;
        }

        if (world.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        world.setBlock(cropPos, crop, Block.UPDATE_ALL);
        if (!player.getAbilities().instabuild) {
            player.getItemInHand(hand).shrink(1);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    private static InteractionResult placeInvertedTallPlant(Player player, Level world, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        if (hit.getDirection() != Direction.DOWN) {
            return InteractionResult.PASS;
        }

        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof DoublePlantBlock tallPlantBlock)) {
            return InteractionResult.PASS;
        }

        BlockPos supportPos = hit.getBlockPos();
        BlockPos lowerPos = supportPos.below();
        BlockPos upperPos = supportPos.below(2);
        if (upperPos.getY() < world.getMinY()
                || !world.getBlockState(lowerPos).canBeReplaced()
                || !world.getBlockState(upperPos).canBeReplaced()) {
            return InteractionResult.PASS;
        }

        BlockState lowerState = tallPlantBlock.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER);
        if (!lowerState.canSurvive(new InvertedSupportWorldView(world, lowerPos), lowerPos)) {
            return InteractionResult.PASS;
        }

        if (world.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        BlockState upperState = tallPlantBlock.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        int flags = Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE;
        world.setBlock(lowerPos, DoublePlantBlock.copyWaterloggedFrom(world, lowerPos, lowerState), flags);
        world.setBlock(upperPos, DoublePlantBlock.copyWaterloggedFrom(world, upperPos, upperState), flags);

        SoundType soundGroup = lowerState.getSoundType();
        world.playSound(null, lowerPos, lowerState.getSoundType().getPlaceSound(), SoundSource.BLOCKS,
                (soundGroup.getVolume() + 1.0F) / 2.0F, soundGroup.getPitch() * 0.8F);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    private static InteractionResult placeInvertedCeilingDoor(Player player, Level world, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        if (hit.getDirection() != Direction.DOWN) {
            return InteractionResult.PASS;
        }

        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof DoorBlock doorBlock)) {
            return InteractionResult.PASS;
        }

        BlockPos supportPos = hit.getBlockPos();
        BlockState supportState = world.getBlockState(supportPos);
        if (!supportState.isFaceSturdy(world, supportPos, Direction.DOWN)) {
            return InteractionResult.PASS;
        }

        BlockPos upperPos = supportPos.below();
        BlockPos lowerPos = supportPos.below(2);
        if (lowerPos.getY() < world.getMinY() || !world.getBlockState(lowerPos).canBeReplaced() || !world.getBlockState(upperPos).canBeReplaced()) {
            return InteractionResult.PASS;
        }

        if (world.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        boolean powered = world.hasNeighborSignal(lowerPos) || world.hasNeighborSignal(upperPos);
        BlockState lowerState = doorBlock.defaultBlockState();
        if (lowerState.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            lowerState = lowerState.setValue(BlockStateProperties.HORIZONTAL_FACING, player.getDirection());
        }
        if (lowerState.hasProperty(BlockStateProperties.DOOR_HINGE)) {
            lowerState = lowerState.setValue(BlockStateProperties.DOOR_HINGE, DoorHingeSide.LEFT);
        }
        if (lowerState.hasProperty(BlockStateProperties.OPEN)) {
            lowerState = lowerState.setValue(BlockStateProperties.OPEN, powered);
        }
        if (lowerState.hasProperty(BlockStateProperties.POWERED)) {
            lowerState = lowerState.setValue(BlockStateProperties.POWERED, powered);
        }
        if (lowerState.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            lowerState = lowerState.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER);
        }

        BlockState upperState = lowerState;
        if (upperState.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            upperState = upperState.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        }

        int flags = Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE;
        world.setBlock(lowerPos, lowerState, flags);
        world.setBlock(upperPos, upperState, flags);
        doorBlock.setPlacedBy(world, lowerPos, lowerState, player, stack);

        SoundType soundGroup = lowerState.getSoundType();
        world.playSound(null, lowerPos, lowerState.getSoundType().getPlaceSound(), SoundSource.BLOCKS,
                (soundGroup.getVolume() + 1.0F) / 2.0F, soundGroup.getPitch() * 0.8F);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    private static BlockState cropForSeed(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.WHEAT_SEEDS) {
            return Blocks.WHEAT.defaultBlockState();
        }
        if (item == Items.CARROT) {
            return Blocks.CARROTS.defaultBlockState();
        }
        if (item == Items.POTATO) {
            return Blocks.POTATOES.defaultBlockState();
        }
        if (item == Items.BEETROOT_SEEDS) {
            return Blocks.BEETROOTS.defaultBlockState();
        }
        return null;
    }

    private static boolean launchOne(ServerLevel world, BlockPos pos, Vec3 velocity, double gravityY, double riseLimit) {
        BlockState state = world.getBlockState(pos);
        if (!canMove(world, pos, state)) {
            return false;
        }

        world.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        GravityBlockEntity entity = new GravityBlockEntity(
                world,
                pos.getX() + 0.5D,
                pos.getY(),
                pos.getZ() + 0.5D,
                state,
                velocity,
                Math.abs(gravityY)
        );
        entity.setGravityY(gravityY);
        if (riseLimit > 0.0D) {
            entity.setRiseLimit(riseLimit);
        }
        world.addFreshEntity(entity);
        return true;
    }

    private static boolean canMove(ServerLevel world, BlockPos pos, BlockState state) {
        if (state.isAir() || !state.getFluidState().isEmpty() || isGravityImmune(state)) {
            return false;
        }
        if (state.getDestroySpeed(world, pos) < 0) {
            return false;
        }
        BlockEntity blockEntity = world.getBlockEntity(pos);
        return blockEntity == null;
    }

    private static boolean isGravityImmune(BlockState state) {
        return state.is(Blocks.BEDROCK)
                || state.is(Blocks.OBSIDIAN)
                || state.is(Blocks.REINFORCED_DEEPSLATE)
                || state.is(Blocks.BARRIER);
    }

    private static Vec3 velocityFor(ServerPlayer player, LaunchMode mode) {
        if (mode == LaunchMode.UP) {
            return new Vec3(0.0D, UP_SPEED, 0.0D);
        }

        double yawRad = Math.toRadians(player.getYRot() + 90.0F);
        return new Vec3(Math.cos(yawRad) * RIGHT_SPEED, 0.08D, Math.sin(yawRad) * RIGHT_SPEED);
    }

    private static void startSelfForceMotion(ServerPlayer player, Vec3 direction) {
        UUID uuid = player.getUUID();
        DirectedEntityGravity directed = ENTITY_GRAVITY.remove(uuid);
        if (directed != null) {
            finishDirectedEntityGravity(player, directed);
        }
        SELF_FORCE_RECOVERY_TICKS.remove(uuid);
        SELF_FORCE_IMPACT_COOLDOWNS.remove(uuid);
        SERVER_INVERTED_PLAYER_STATES.remove(uuid);
        player.setNoGravity(false);
        double force = getSelectedGravity(player);
        int ticks = GravityConfig.getInstance().getForceDurationTicks();
        SELF_FORCE_MOTIONS.put(uuid, new SelfForceMotion(player.level().dimension(), direction, force, ticks, player.getDeltaMovement()));
        syncClearDirectedEntityGravity(player);
        player.displayClientMessage(Component.literal("\u00a7b[重力] 自身受力，力=" + formatGravityMultiplier(force)), true);
    }

    private static void tickSelfForceMotions(MinecraftServer server) {
        for (Map.Entry<UUID, SelfForceMotion> entry : SELF_FORCE_MOTIONS.entrySet()) {
            UUID uuid = entry.getKey();
            SelfForceMotion motion = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null || !player.isAlive() || motion.ticks() <= 0
                    || !motion.world().equals(player.level().dimension()) || !hasEnergy(player)) {
                SELF_FORCE_MOTIONS.remove(uuid, motion);
                SELF_FORCE_IMPACT_COOLDOWNS.remove(uuid);
                continue;
            }

            damageSelfForceImpact(player, motion);
            player.setNoGravity(false);
            Vec3 velocity = player.getDeltaMovement().add(motion.direction().scale(motion.acceleration()));
            velocity = clampSpeed(velocity, SELF_FORCE_MAX_SPEED);
            velocity = new Vec3(velocity.x * SELF_FORCE_HORIZONTAL_DAMPING, velocity.y, velocity.z * SELF_FORCE_HORIZONTAL_DAMPING);
            if (shouldBeginLandingRecovery(player, velocity)) {
                SELF_FORCE_MOTIONS.remove(uuid, motion);
                SELF_FORCE_IMPACT_COOLDOWNS.remove(uuid);
                beginSelfForceRecovery(player, velocity);
                continue;
            }
            player.setDeltaMovement(velocity);
            player.hurtMarked = true;
            player.fallDistance = 0.0F;

            SelfForceMotion ticked = motion.withPreviousVelocity(velocity).ticked();
            if (ticked.ticks() <= 0) {
                SELF_FORCE_MOTIONS.remove(uuid, motion);
                SELF_FORCE_IMPACT_COOLDOWNS.remove(uuid);
            } else {
                SELF_FORCE_MOTIONS.replace(uuid, motion, ticked);
            }
        }
    }

    private static void damageSelfForceImpact(ServerPlayer player, SelfForceMotion motion) {
        if (!(player.level() instanceof ServerLevel world) || !player.horizontalCollision) {
            return;
        }

        UUID uuid = player.getUUID();
        if (SELF_FORCE_IMPACT_COOLDOWNS.containsKey(uuid)) {
            return;
        }

        Vec3 previousVelocity = motion.previousVelocity();
        Vec3 currentVelocity = player.getDeltaMovement();
        double previousHorizontalSpeed = Math.sqrt(previousVelocity.x * previousVelocity.x + previousVelocity.z * previousVelocity.z);
        double currentHorizontalSpeed = Math.sqrt(currentVelocity.x * currentVelocity.x + currentVelocity.z * currentVelocity.z);
        double speedLoss = previousHorizontalSpeed - currentHorizontalSpeed;
        if (speedLoss <= SELF_FORCE_GLIDE_COLLISION_MIN_SPEED_LOSS) {
            return;
        }

        float damage = (float) (speedLoss * 10.0D - 3.0D);
        if (damage <= 0.0F) {
            return;
        }

        if (player.hurtServer(world, world.damageSources().flyIntoWall(), damage)) {
            SELF_FORCE_IMPACT_COOLDOWNS.put(uuid, SELF_FORCE_IMPACT_COOLDOWN_TICKS);
            Vec3 velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.scale(0.35D));
            player.hurtMarked = true;
        }
    }

    private static void tickNaturalLandingRecovery(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Vec3 velocity = player.getDeltaMovement();
            if (!shouldBeginLandingRecovery(player, velocity)) {
                continue;
            }
            DirectedEntityGravity directed = ENTITY_GRAVITY.remove(player.getUUID());
            if (directed != null) {
                player.setNoGravity(directed.previousNoGravity());
            }
            SELF_FORCE_MOTIONS.remove(player.getUUID());
            SELF_FORCE_IMPACT_COOLDOWNS.remove(player.getUUID());
            beginSelfForceRecovery(player, velocity);
        }
    }

    private static boolean shouldBeginLandingRecovery(ServerPlayer player, Vec3 nextVelocity) {
        if (player == null || nextVelocity == null || player.onGround() || !player.isAlive()) {
            return false;
        }
        if (!isHoldingGravityWand(player)) {
            return false;
        }
        if (player.isSpectator() || player.getAbilities().flying || player.isInWater() || player.isInLava()) {
            return false;
        }
        if (SELF_FORCE_RECOVERY_TICKS.containsKey(player.getUUID()) || hasNonNormalSurfaceGravity(player)) {
            return false;
        }

        double fallSpeed = -nextVelocity.y;
        if (fallSpeed < SELF_FORCE_LANDING_MIN_FALL_SPEED) {
            return false;
        }

        double probeDistance = Math.clamp(
                fallSpeed * SELF_FORCE_LANDING_SPEED_LOOKAHEAD + 0.35D,
                SELF_FORCE_LANDING_MIN_PROBE_DISTANCE,
                SELF_FORCE_LANDING_MAX_PROBE_DISTANCE
        );
        return hasLandingCollisionBelow(player, probeDistance);
    }

    private static boolean hasLandingCollisionBelow(ServerPlayer player, double distance) {
        if (!(player.level() instanceof ServerLevel world) || distance <= 0.0D) {
            return false;
        }

        AABB box = player.getBoundingBox();
        double centerX = (box.minX + box.maxX) * 0.5D;
        double centerZ = (box.minZ + box.maxZ) * 0.5D;
        double halfX = Math.max(0.0D, (box.maxX - box.minX) * 0.5D - SELF_FORCE_LANDING_EDGE_PADDING);
        double halfZ = Math.max(0.0D, (box.maxZ - box.minZ) * 0.5D - SELF_FORCE_LANDING_EDGE_PADDING);
        double startY = box.minY + 0.04D;

        return raycastLandingCollision(world, player, centerX, startY, centerZ, distance)
                || raycastLandingCollision(world, player, centerX - halfX, startY, centerZ - halfZ, distance)
                || raycastLandingCollision(world, player, centerX - halfX, startY, centerZ + halfZ, distance)
                || raycastLandingCollision(world, player, centerX + halfX, startY, centerZ - halfZ, distance)
                || raycastLandingCollision(world, player, centerX + halfX, startY, centerZ + halfZ, distance);
    }

    private static boolean raycastLandingCollision(ServerLevel world, ServerPlayer player, double x, double y, double z, double distance) {
        Vec3 start = new Vec3(x, y, z);
        Vec3 end = new Vec3(x, y - distance, z);
        BlockHitResult hit = world.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                player
        ));
        return hit.getType() != HitResult.Type.MISS;
    }

    private static void tickPlayerGravityEnergy(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID uuid = player.getUUID();
            double energy = getEnergy(player);
            int stage = gravityStage(player);
            GravityConfig config = GravityConfig.getInstance();
            boolean selfForceActive = SELF_FORCE_MOTIONS.containsKey(uuid);
            boolean extractingActive = EXTRACTING_BLOCK_GROUPS.containsKey(uuid);
            boolean heldActive = HELD_BLOCK_GROUPS.containsKey(uuid);
            Direction surfaceDirection = SERVER_SURFACE_GRAVITY_PLAYERS.get(uuid);
            if (surfaceDirection != null && !isMainHandHoldingGravityWand(player)) {
                clearSurfaceGravity(player);
                surfaceDirection = null;
            }
            double drain = 0.0D;
            if (selfForceActive) {
                drain += config.getSelfForceDrain(stage) / 20.0D;
            }
            if (extractingActive) {
                drain += config.getBlockExtractDrain(stage) / 20.0D;
            }
            if (heldActive) {
                drain += config.getBlockHoldDrain(stage) / 20.0D;
            }
            drain += surfaceMovementDrain(player, surfaceDirection, config.getSurfaceMoveDrainPerBlock());
            double regen = drain > 0.0D ? 0.0D : GravityConfig.getInstance().getEnergyRegen(stage) / 20.0D;
            double next = Math.clamp(energy + regen - drain, 0.0D, MAX_GRAVITY_ENERGY);
            PLAYER_ENERGY.put(uuid, next);
            if (drain > 0.0D && next <= 0.0D) {
                DirectedEntityGravity directed = ENTITY_GRAVITY.remove(uuid);
                if (directed != null) {
                    finishDirectedEntityGravity(player, directed);
                }
                SELF_FORCE_MOTIONS.remove(uuid);
                SELF_FORCE_IMPACT_COOLDOWNS.remove(uuid);
                clearExtractingBlockGroup(uuid, true);
                clearHeldBlockGroup(uuid, true);
                syncExtractPose(player, 0);
                removeExtractingSpeedPenalty(player);
                if (surfaceDirection != null) {
                    clearSurfaceGravity(player);
                }
                player.displayClientMessage(Component.literal("\u00a7c[重力] 能量已耗尽"), true);
            }
            int syncTicks = ENERGY_SYNC_TICKS.merge(uuid, 1, Integer::sum);
            if (syncTicks >= ENERGY_SYNC_INTERVAL_TICKS || Math.abs(next - energy) > 0.5D) {
                ENERGY_SYNC_TICKS.put(uuid, 0);
                syncEnergyTo(player);
            }
        }
    }

    private static double surfaceMovementDrain(ServerPlayer player, Direction surfaceDirection, float drainPerBlock) {
        if (player == null || surfaceDirection == null || surfaceDirection == Direction.DOWN || drainPerBlock <= 0.0F) {
            if (player != null) {
                SURFACE_DISTANCE_ANCHORS.remove(player.getUUID());
            }
            return 0.0D;
        }

        UUID uuid = player.getUUID();
        SurfaceDistanceAnchor current = new SurfaceDistanceAnchor(player.level().dimension(), surfaceDirection, player.position());
        SurfaceDistanceAnchor previous = SURFACE_DISTANCE_ANCHORS.put(uuid, current);
        if (previous == null || previous.direction() != surfaceDirection || !previous.world().equals(current.world())) {
            return 0.0D;
        }

        double distance = surfacePlaneDistance(previous.pos(), current.pos(), surfaceDirection);
        if (!Double.isFinite(distance) || distance <= 1.0E-6D) {
            return 0.0D;
        }
        return distance * drainPerBlock;
    }

    private static double surfacePlaneDistance(Vec3 from, Vec3 to, Direction downDirection) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        return switch (downDirection.getAxis()) {
            case X -> Math.sqrt(dy * dy + dz * dz);
            case Y -> Math.sqrt(dx * dx + dz * dz);
            case Z -> Math.sqrt(dx * dx + dy * dy);
        };
    }

    private static void beginSelfForceRecovery(ServerPlayer player) {
        beginSelfForceRecovery(player, player == null ? Vec3.ZERO : player.getDeltaMovement());
    }

    private static void beginSelfForceRecovery(ServerPlayer player, Vec3 entryVelocity) {
        if (player == null) {
            return;
        }
        UUID uuid = player.getUUID();
        if (!isHoldingGravityWand(player)) {
            SELF_FORCE_RECOVERY_TICKS.remove(uuid);
            player.setNoGravity(false);
            player.fallDistance = 0.0F;
            syncClearDirectedEntityGravity(player);
            return;
        }
        SELF_FORCE_RECOVERY_TICKS.put(uuid, 80);
        SELF_FORCE_IMPACT_COOLDOWNS.remove(uuid);
        SERVER_INVERTED_PLAYER_STATES.remove(uuid);
        player.setNoGravity(false);
        player.fallDistance = 0.0F;
        Vec3 velocity = entryVelocity == null ? player.getDeltaMovement() : entryVelocity;
        double recoveryY = Math.clamp(velocity.y, -0.08D, -0.04D);
        player.setDeltaMovement(velocity.x * 0.35D, recoveryY, velocity.z * 0.35D);
        player.hurtMarked = true;
        if (player.level() instanceof ServerLevel world) {
            world.sendParticles(ParticleTypes.CLOUD,
                    player.getX(), player.getBoundingBox().minY + 0.08D, player.getZ(),
                    18, 0.28D, 0.04D, 0.28D, 0.035D);
        }
        syncClearDirectedEntityGravity(player);
    }

    private static void tickSelfForceRecovery(MinecraftServer server) {
        for (Map.Entry<UUID, Integer> entry : SELF_FORCE_RECOVERY_TICKS.entrySet()) {
            UUID uuid = entry.getKey();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null || !player.isAlive()) {
                SELF_FORCE_RECOVERY_TICKS.remove(uuid, entry.getValue());
                continue;
            }
            if (!isHoldingGravityWand(player)) {
                SELF_FORCE_RECOVERY_TICKS.remove(uuid, entry.getValue());
                player.setNoGravity(false);
                player.fallDistance = 0.0F;
                syncClearDirectedEntityGravity(player);
                continue;
            }
            ENTITY_GRAVITY.remove(uuid);
            SERVER_INVERTED_PLAYER_STATES.remove(uuid);
            player.setNoGravity(false);
            player.fallDistance = 0.0F;
            Vec3 velocity = player.getDeltaMovement();
            double recoveryY = Math.clamp(velocity.y, -0.08D, -0.04D);
            if (Math.abs(recoveryY - velocity.y) > 1.0E-5D) {
                player.setDeltaMovement(velocity.x * 0.75D, recoveryY, velocity.z * 0.75D);
                player.hurtMarked = true;
            }
            syncClearDirectedEntityGravity(player);
            int next = entry.getValue() - 1;
            if (player.onGround() || next <= 0) {
                SELF_FORCE_RECOVERY_TICKS.remove(uuid, entry.getValue());
            } else {
                SELF_FORCE_RECOVERY_TICKS.replace(uuid, entry.getValue(), next);
            }
        }
    }

    private static void tickNonNormalFallReset(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID uuid = player.getUUID();
            Vec3 down = nonNormalFallDown(player);
            if (down == null) {
                NON_NORMAL_FALL_STATES.remove(uuid);
                continue;
            }

            double speed = player.getDeltaMovement().dot(down);
            NonNormalFallState state = NON_NORMAL_FALL_STATES.get(uuid);
            if (state == null
                    || !state.world().equals(player.level().dimension())
                    || state.down().dot(down) < NON_NORMAL_FALL_DIRECTION_DOT_MIN) {
                NON_NORMAL_FALL_STATES.put(uuid, new NonNormalFallState(
                        player.level().dimension(), down, player.position(), speed, false));
                continue;
            }

            boolean slowed = state.slowed()
                    || speed + NON_NORMAL_FALL_SPEED_DECAY_EPSILON < state.previousSpeed();
            double distance = player.position().subtract(state.startPos()).dot(down);
            if (distance < 0.0D) {
                NON_NORMAL_FALL_STATES.put(uuid, new NonNormalFallState(
                        player.level().dimension(), down, player.position(), speed, false));
                continue;
            }

            NON_NORMAL_FALL_STATES.put(uuid, new NonNormalFallState(
                    state.world(), down, state.startPos(), speed, slowed));
            if (distance < NON_NORMAL_FALL_RESET_DISTANCE || slowed) {
                continue;
            }

            resetPlayerToNormalGravity(player, down);
            NON_NORMAL_FALL_STATES.remove(uuid);
            player.displayClientMessage(Component.literal("§c[重力] 检测到失足下落，已回归正常重力"), true);
        }
    }

    private static Vec3 nonNormalFallDown(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.onGround()) {
            return null;
        }
        if (player.isSpectator() || player.getAbilities().flying || player.isInWater() || player.isInLava() || player.isPassenger()) {
            return null;
        }

        UUID uuid = player.getUUID();
        Direction surfaceDirection = SERVER_SURFACE_GRAVITY_PLAYERS.get(uuid);
        Vec3 down = null;
        if (surfaceDirection != null && surfaceDirection != Direction.DOWN) {
            down = SurfaceGravityBasis.directionVector(surfaceDirection);
        } else if (ENTITY_GRAVITY.containsKey(uuid) || SELF_FORCE_MOTIONS.containsKey(uuid)) {
            down = new Vec3(0.0D, -1.0D, 0.0D);
        }

        if (down == null || down.lengthSqr() <= 1.0E-8D) {
            return null;
        }
        Vec3 normalized = down.normalize();
        return player.getDeltaMovement().dot(normalized) > NON_NORMAL_FALL_MIN_SPEED ? normalized : null;
    }

    private static void resetPlayerToNormalGravity(ServerPlayer player, Vec3 fallDown) {
        if (player == null) {
            return;
        }
        UUID uuid = player.getUUID();
        ENTITY_GRAVITY.remove(uuid);
        SELF_FORCE_MOTIONS.remove(uuid);
        SELF_FORCE_RECOVERY_TICKS.remove(uuid);
        SELF_FORCE_IMPACT_COOLDOWNS.remove(uuid);
        SERVER_INVERTED_PLAYER_STATES.remove(uuid);
        clearSurfaceGravity(player);
        removeNonNormalFallVelocity(player, fallDown);
        player.setNoGravity(false);
        player.fallDistance = 0.0F;
        syncClearDirectedEntityGravity(player);
    }

    private static void removeNonNormalFallVelocity(ServerPlayer player, Vec3 fallDown) {
        if (player == null || fallDown == null || fallDown.lengthSqr() <= 1.0E-8D) {
            return;
        }
        Vec3 down = fallDown.normalize();
        if (down.y <= -0.5D) {
            return;
        }
        Vec3 velocity = player.getDeltaMovement();
        double fallSpeed = velocity.dot(down);
        if (fallSpeed <= 0.0D) {
            return;
        }
        player.setDeltaMovement(velocity.subtract(down.scale(fallSpeed)));
        player.hurtMarked = true;
    }

    private static void tickExtractingBlockGroups(MinecraftServer server) {
        for (Map.Entry<UUID, ExtractingBlockGroup> entry : EXTRACTING_BLOCK_GROUPS.entrySet()) {
            UUID ownerUuid = entry.getKey();
            ExtractingBlockGroup group = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(ownerUuid);
            if (player == null || !player.isAlive() || !isHoldingGravityWand(player)
                    || !group.world.equals(player.level().dimension())) {
                clearExtractingBlockGroup(ownerUuid, true);
                if (player != null) {
                    syncExtractPose(player, 0);
                    removeExtractingSpeedPenalty(player);
                }
                continue;
            }
            applyExtractingSpeedPenalty(player);
            group.age++;
            spawnDueExtractingBlocks(worldFor(server, group.world), player, group);
            group.blocks.removeIf(held -> held.entity() == null || !held.entity().isAlive());
            if (group.blocks.isEmpty() && group.pendingBlocks.isEmpty()) {
                EXTRACTING_BLOCK_GROUPS.remove(ownerUuid, group);
                syncExtractPose(player, 0);
                removeExtractingSpeedPenalty(player);
                continue;
            }
            boolean complete = group.age >= group.totalTicks && group.pendingBlocks.isEmpty();
            for (HeldBlock held : group.blocks) {
                if (held.entity().isExtracting()) {
                    complete = false;
                    break;
                }
            }
            if (!complete) {
                continue;
            }
            EXTRACTING_BLOCK_GROUPS.remove(ownerUuid, group);
            HeldBlockGroup heldGroup = new HeldBlockGroup(group.world, group.blocks, group.massKg, player.level());
            HELD_BLOCK_GROUPS.put(ownerUuid, heldGroup);
            syncExtractPose(player, 0);
            removeExtractingSpeedPenalty(player);
            player.displayClientMessage(Component.literal("\u00a7b[重力] 方块汇聚完成"), true);
        }
    }

    private static ServerLevel worldFor(MinecraftServer server, ResourceKey<Level> key) {
        return server.getLevel(key);
    }

    private static void spawnDueExtractingBlocks(ServerLevel world, ServerPlayer player, ExtractingBlockGroup group) {
        if (world == null || player == null || group.pendingBlocks.isEmpty()) {
            return;
        }
        int flyTicks = group.flyTicks;
        int spawned = 0;
        Iterator<ExtractingBlockPlan> iterator = group.pendingBlocks.iterator();
        while (iterator.hasNext()) {
            ExtractingBlockPlan plan = iterator.next();
            if (plan.spawnTick() > group.age) {
                continue;
            }
            if (spawned >= MAX_BLOCK_GROUP_SPAWNS_PER_TICK) {
                break;
            }
            GravityBlockEntity block = new GravityBlockEntity(
                    world,
                    plan.animationStart().x,
                    plan.animationStart().y,
                    plan.animationStart().z,
                    plan.animationState(),
                    Vec3.ZERO,
                    0.0D
            );
            block.setOwnerUuid(player.getUUID());
            block.setGravityY(0.0D);
            block.setNoGravity(true);
            block.setTemporary(group.totalTicks + HELD_BLOCK_LIFETIME_TICKS);
            block.setPlaceOrDropOnSettle(false);
            block.setExtractionTarget(plan.target(), 0, flyTicks);
            block.setRenderGroup(heldBlockAnchor(player, group.sphereRadius), Math.max(1.0D, group.sphereRadius + 0.75D));
            block.setRenderGroupOwnerId(player.getId());
            block.setSlowFreeSpin(
                    (float) signedAngularVelocity(world, 0.18D, 0.58D),
                    (float) signedAngularVelocity(world, 0.22D, 0.66D),
                    (float) signedAngularVelocity(world, 0.16D, 0.50D)
            );
            if (world.addFreshEntity(block)) {
                group.blocks.add(new HeldBlock(block, plan.offset(), plan.massKg(), plan.hardness()));
                spawned++;
            }
            iterator.remove();
        }
    }

    private static void tickHeldBlockGroups(MinecraftServer server) {
        for (Map.Entry<UUID, HeldBlockGroup> entry : HELD_BLOCK_GROUPS.entrySet()) {
            UUID ownerUuid = entry.getKey();
            HeldBlockGroup group = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(ownerUuid);
            if (player == null || !player.isAlive() || !isHoldingGravityWand(player)
                    || !group.world.equals(player.level().dimension())) {
                clearHeldBlockGroup(ownerUuid, true);
                continue;
            }

            group.tickAngles();
            if (group.age > HELD_BLOCK_LIFETIME_TICKS) {
                clearHeldBlockGroup(ownerUuid, true);
                player.displayClientMessage(Component.literal("\u00a7c[重力] 方块群已消散"), true);
                continue;
            }

            Vec3 anchor = heldBlockAnchor(player, group.sphereRadius);
            Iterator<HeldBlock> iterator = group.blocks.iterator();
            while (iterator.hasNext()) {
                HeldBlock held = iterator.next();
                GravityBlockEntity block = held.entity();
                if (block == null || !block.isAlive()) {
                    iterator.remove();
                    continue;
                }
                Vec3 position = anchor.add(rotateOffset(held.offset(), group.pitch, group.yaw, group.roll));
                block.snapTo(position.x, position.y, position.z, block.getYRot(), block.getXRot());
                block.setDeltaMovement(Vec3.ZERO);
                block.setNoGravity(true);
                block.setGravityY(0.0D);
                block.fallDistance = 0.0F;
            }

            if (group.blocks.isEmpty()) {
                HELD_BLOCK_GROUPS.remove(ownerUuid, group);
            }
        }
    }

    private static void clearHeldBlockGroup(UUID ownerUuid, boolean discard) {
        HeldBlockGroup group = HELD_BLOCK_GROUPS.remove(ownerUuid);
        if (group == null || !discard) {
            return;
        }
        for (HeldBlock held : group.blocks) {
            GravityBlockEntity block = held.entity();
            if (block != null && block.isAlive()) {
                block.discard();
            }
        }
    }

    private static void applyExtractingSpeedPenalty(ServerPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        speed.removeModifier(EXTRACT_SPEED_MODIFIER_ID);
        speed.addTransientModifier(new AttributeModifier(
                EXTRACT_SPEED_MODIFIER_ID,
                EXTRACT_SPEED_MULTIPLIER - 1.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        ));
    }

    private static void removeExtractingSpeedPenalty(ServerPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(EXTRACT_SPEED_MODIFIER_ID);
        }
    }

    private static void broadcastQuakeHint(ServerPlayer caster) {
        MinecraftServer server = caster.getServer();
        if (server == null) {
            return;
        }
        for (ServerPlayer target : server.getPlayerList().getPlayers()) {
            if (target.level() != caster.level()) {
                continue;
            }
            ServerPlayNetworking.send(target, new GravityPackets.QuakeHintS2C(quakeDirection(caster, target), QUAKE_HINT_TICKS));
        }
    }

    private static String quakeDirection(ServerPlayer caster, ServerPlayer target) {
        Vec3 toCaster = caster.position().subtract(target.position());
        Vec3 flat = new Vec3(toCaster.x, 0.0D, toCaster.z);
        if (flat.lengthSqr() < 1.0E-6D) {
            return "脚下";
        }
        Vec3 look = target.getViewVector(1.0F);
        Vec3 forward = new Vec3(look.x, 0.0D, look.z);
        if (forward.lengthSqr() < 1.0E-6D) {
            forward = Vec3.directionFromRotation(0.0F, target.getYRot());
            forward = new Vec3(forward.x, 0.0D, forward.z);
        }
        forward = forward.normalize();
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        Vec3 dir = flat.normalize();
        double angle = Math.atan2(dir.dot(right), dir.dot(forward));
        int sector = Math.floorMod((int) Math.round(angle / (Math.PI / 4.0D)), 8);
        return switch (sector) {
            case 0 -> "正前方";
            case 1 -> "右前方";
            case 2 -> "右方";
            case 3 -> "右后方";
            case 4 -> "正后方";
            case 5 -> "左后方";
            case 6 -> "左方";
            default -> "左前方";
        };
    }

    private static void clearExtractingBlockGroup(UUID ownerUuid, boolean discard) {
        ExtractingBlockGroup group = EXTRACTING_BLOCK_GROUPS.remove(ownerUuid);
        if (group == null || !discard) {
            return;
        }
        for (HeldBlock held : group.blocks) {
            GravityBlockEntity block = held.entity();
            if (block != null && block.isAlive()) {
                block.discard();
            }
        }
    }

    private static void cleanupPlayerGravity(ServerPlayer player, boolean discardBlocks) {
        if (player == null) {
            return;
        }
        UUID ownerUuid = player.getUUID();
        SELF_FORCE_MOTIONS.remove(ownerUuid);
        SELF_FORCE_RECOVERY_TICKS.remove(ownerUuid);
        SELF_FORCE_IMPACT_COOLDOWNS.remove(ownerUuid);
        NON_NORMAL_FALL_STATES.remove(ownerUuid);
        SURFACE_DISTANCE_ANCHORS.remove(ownerUuid);
        clearExtractingBlockGroup(ownerUuid, discardBlocks);
        clearHeldBlockGroup(ownerUuid, discardBlocks);
        for (ServerLevel world : player.getServer().getAllLevels()) {
            for (GravityBlockEntity block : world.getEntitiesOfClass(GravityBlockEntity.class, new AABB(-30000000, -2048, -30000000, 30000000, 4096, 30000000),
                    block -> ownerUuid.equals(block.getOwnerUuid()))) {
                if (discardBlocks) {
                    block.discard();
                }
            }
        }
        syncExtractPose(player, 0);
        removeExtractingSpeedPenalty(player);
    }

    private static List<Integer> stagedExtractionDelays(int count, int totalTicks) {
        List<Integer> delays = new ArrayList<>(Math.max(0, count));
        if (count <= 0) {
            return delays;
        }
        if (count == 1 || totalTicks <= 1) {
            delays.add(0);
            return delays;
        }
        int flyTicks = Math.max(1, totalTicks / 2);
        int maxDelay = Math.max(0, totalTicks - flyTicks);
        int[] weights = {1, 3, 5, 3, 1};
        int assigned = 0;
        for (int stage = 0; stage < weights.length; stage++) {
            int stageCount;
            if (stage == weights.length - 1) {
                stageCount = count - assigned;
            } else {
                stageCount = (int) Math.round(count * (weights[stage] / 13.0D));
                stageCount = Math.clamp(stageCount, 0, count - assigned);
            }
            int stageStart = Math.round(maxDelay * (stage / 5.0F));
            int stageEnd = Math.round(maxDelay * ((stage + 1) / 5.0F));
            for (int i = 0; i < stageCount; i++) {
                double local = stageCount <= 1 ? 0.5D : (i + 0.5D) / stageCount;
                delays.add(Math.clamp((int) Math.round(stageStart + (stageEnd - stageStart) * local), 0, maxDelay));
            }
            assigned += stageCount;
        }
        delays.sort(Integer::compareTo);
        return delays;
    }

    public static double getEnergy(ServerPlayer player) {
        if (player == null) {
            return MAX_GRAVITY_ENERGY;
        }
        return PLAYER_ENERGY.computeIfAbsent(player.getUUID(), ignored -> MAX_GRAVITY_ENERGY);
    }

    private static boolean consumeEnergy(ServerPlayer player, double amount) {
        if (player == null || amount <= 0.0D || player.isCreative()) {
            syncEnergyTo(player);
            return true;
        }
        double energy = getEnergy(player);
        if (energy + 1.0E-6D < amount) {
            syncEnergyTo(player);
            return false;
        }
        PLAYER_ENERGY.put(player.getUUID(), Math.max(0.0D, energy - amount));
        syncEnergyTo(player);
        return true;
    }

    private static boolean hasEnergy(ServerPlayer player) {
        return player == null || player.isCreative() || getEnergy(player) > 0.0D;
    }

    private static void syncEnergyTo(ServerPlayer player) {
        if (player != null) {
            ServerPlayNetworking.send(player, new GravityPackets.EnergyS2C(getEnergy(player), MAX_GRAVITY_ENERGY));
        }
    }

    private static void syncExtractPose(ServerPlayer player, int ticks) {
        if (player == null || player.getServer() == null) {
            return;
        }
        GravityPackets.ExtractPoseS2C packet = new GravityPackets.ExtractPoseS2C(player.getId(), Math.max(0, ticks));
        for (ServerPlayer target : player.getServer().getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(target, packet);
        }
    }

    private static void tickThrownDamageCooldowns() {
        THROWN_DAMAGE_COOLDOWNS.entrySet().removeIf(entry -> entry.getValue() <= 1);
        THROWN_DAMAGE_COOLDOWNS.replaceAll((key, ticks) -> ticks - 1);
    }

    private static void tickSelfForceImpactCooldowns() {
        SELF_FORCE_IMPACT_COOLDOWNS.entrySet().removeIf(entry -> entry.getValue() <= 1);
        SELF_FORCE_IMPACT_COOLDOWNS.replaceAll((key, ticks) -> ticks - 1);
    }

    private static void tickThrownBlocks(ServerLevel world) {
        for (Map.Entry<UUID, ThrownBlockData> entry : THROWN_BLOCKS.entrySet()) {
            UUID blockUuid = entry.getKey();
            ThrownBlockData data = entry.getValue();
            if (!data.world.equals(world.dimension())) {
                continue;
            }

            Entity entity = world.getEntity(blockUuid);
            if (!(entity instanceof GravityBlockEntity block) || !block.isAlive()) {
                THROWN_BLOCKS.remove(blockUuid, data);
                if (THROWN_BLOCKS.values().stream().noneMatch(other -> other.groupId.equals(data.groupId))) {
                    THROWN_GROUP_IMPACTS.remove(data.groupId);
                }
                continue;
            }

            if (data.forceTicks > 0 && data.acceleration > 0.0D) {
                block.setDeltaMovement(clampSpeed(block.getDeltaMovement().add(data.forceDirection.scale(data.acceleration)), THROW_MAX_SPEED));
                data.forceTicks--;
            }

            if ((block.onGround() || block.verticalCollision) && THROWN_GROUP_IMPACTS.add(data.groupId)) {
                spawnThrownBlockImpactParticles(world, block.position(), data);
            }
            damageThrownBlockTargets(world, block, data);
        }
    }

    private static void spawnThrownBlockImpactParticles(ServerLevel world, Vec3 pos, ThrownBlockData data) {
        double radius = Math.clamp(1.5D + Math.sqrt(Math.max(1.0D, data.groupMassKg)) * 0.12D, 2.0D, 8.0D);
        world.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y + 0.15D, pos.z, 4, radius * 0.16D, 0.08D, radius * 0.16D, 0.02D);
        world.sendParticles(ParticleTypes.POOF, pos.x, pos.y + 0.1D, pos.z, 80, radius * 0.55D, 0.18D, radius * 0.55D, 0.08D);
        world.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y + 0.08D, pos.z, 48, radius * 0.45D, 0.04D, radius * 0.45D, 0.05D);
        for (int i = 0; i < 64; i++) {
            double angle = Math.PI * 2.0D * i / 64.0D;
            double r = radius * (0.35D + 0.65D * ((i % 8) / 7.0D));
            double x = pos.x + Math.cos(angle) * r;
            double z = pos.z + Math.sin(angle) * r;
            world.sendParticles(ParticleTypes.SWEEP_ATTACK, x, pos.y + 0.08D, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static void damageThrownBlockTargets(ServerLevel world, GravityBlockEntity block, ThrownBlockData data) {
        Vec3 velocity = block.getDeltaMovement();
        double speedMetersPerSecond = velocity.length() * 20.0D;
        if (speedMetersPerSecond < 1.0D || data.groupMassKg <= 0.0D) {
            return;
        }

        float damage = (float) (kineticDamage(data.groupMassKg, speedMetersPerSecond) * Math.max(0.0D, data.averageHardness));
        if (damage <= 0.0F) {
            return;
        }
        damage = Math.max(1.0F, damage);

        AABB damageBox = block.getBoundingBox().inflate(THROW_DAMAGE_PADDING);
        List<LivingEntity> targets = world.getEntitiesOfClass(LivingEntity.class, damageBox,
                target -> target.isAlive()
                        && !target.getUUID().equals(data.ownerUuid)
                        && !(target instanceof Player targetPlayer && targetPlayer.isSpectator()));
        for (LivingEntity target : targets) {
            String cooldownKey = data.groupId + ":" + target.getUUID();
            if (THROWN_DAMAGE_COOLDOWNS.containsKey(cooldownKey)) {
                continue;
            }
            if (target.hurtServer(world, world.damageSources().fallingBlock(block), damage)) {
                THROWN_DAMAGE_COOLDOWNS.put(cooldownKey, THROW_DAMAGE_COOLDOWN_TICKS);
                block.setDeltaMovement(block.getDeltaMovement().scale(0.65D));
            }
        }
    }

    private static void applyEntityGravity(ServerLevel world) {
        for (Map.Entry<UUID, DirectedEntityGravity> entry : ENTITY_GRAVITY.entrySet()) {
            UUID entityId = entry.getKey();
            DirectedEntityGravity gravity = entry.getValue();
            if (!gravity.world().equals(world.dimension())) {
                continue;
            }

            Entity entity = world.getEntity(entityId);
            if (entity == null || !entity.isAlive()) {
                ENTITY_GRAVITY.remove(entityId, gravity);
                continue;
            }

            if (entity instanceof ServerPlayer) {
                continue;
            }

            if (gravity.expired() || shouldIgnoreInvertedPull(entity)) {
                ENTITY_GRAVITY.remove(entityId, gravity);
                finishDirectedEntityGravity(entity, gravity);
                continue;
            }

            entity.setNoGravity(true);
            Vec3 force = composedForce(entity, gravity);
            Vec3 velocity = applyGroundFriction(entity, entity.getDeltaMovement().add(force));
            entity.setDeltaMovement(velocity);
            if (force.y > 0.0D) {
                entity.fallDistance = 0.0F;
            }
            DirectedEntityGravity ticked = gravity.ticked();
            if (ticked.expired()) {
                ENTITY_GRAVITY.remove(entityId, gravity);
                finishDirectedEntityGravity(entity, gravity);
            } else {
                ENTITY_GRAVITY.replace(entityId, gravity, ticked);
            }
        }
    }

    private static void tickAreaGravity(ServerLevel world) {
        for (AreaGravityField field : AREA_FIELDS) {
            if (field.clientSynced || !field.world.equals(world.dimension())) {
                continue;
            }
            if (field.ticks == INFINITE_AREA_TICKS) {
                continue;
            }
            field.ticks--;
            if (field.ticks <= 0) {
                AREA_FIELDS.remove(field);
                broadcastClearAreaGravity(world, field, false);
                resetInvertedPlayersOutsideAreas(world);
                saveServerAreas(world.getServer());
            }
        }
    }

    private static void ensureServerAreasLoaded(MinecraftServer server) {
        if (serverAreasLoaded) {
            return;
        }
        serverAreasLoaded = true;
        Path path = areaSavePath(server);
        if (!Files.exists(path)) {
            return;
        }

        try (Reader reader = Files.newBufferedReader(path)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray areas = root.getAsJsonArray("areas");
            if (areas == null) {
                return;
            }

            for (JsonElement element : areas) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject area = element.getAsJsonObject();
                ResourceKey<Level> world = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(area.get("world").getAsString()));
                UUID id = area.has("id") ? UUID.fromString(area.get("id").getAsString()) : UUID.randomUUID();
                BlockPos center = new BlockPos(area.get("x").getAsInt(), area.get("y").getAsInt(), area.get("z").getAsInt());
                int radius = area.get("radius").getAsInt();
                int height = area.has("height") ? area.get("height").getAsInt() : DEFAULT_AREA_HEIGHT;
                GravityAreaSpec spec = area.has("shape")
                        ? new GravityAreaSpec(
                        GravityAreaSpec.Shape.byId(area.get("shape").getAsInt()),
                        GravityAreaSpec.Half.byId(area.has("half") ? area.get("half").getAsInt() : GravityAreaSpec.Half.LOWER.ordinal()),
                        area.has("sizeX") ? area.get("sizeX").getAsInt() : radius,
                        area.has("sizeY") ? area.get("sizeY").getAsInt() : height,
                        area.has("sizeZ") ? area.get("sizeZ").getAsInt() : radius
                )
                        : GravityAreaSpec.legacy(radius, height);
                int ticks = area.get("ticks").getAsInt();
                double gravity = area.get("gravity").getAsDouble();
                AREA_FIELDS.add(new AreaGravityField(id, world, center, spec, ticks, gravity, false));
            }
        } catch (RuntimeException | IOException ignored) {
            // Corrupt debug-area data should not prevent a world from loading.
        }

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            syncAreaGravityTo(player);
        }
    }

    private static void saveServerAreas(MinecraftServer server) {
        if (!serverAreasLoaded) {
            return;
        }

        JsonObject root = new JsonObject();
        JsonArray areas = new JsonArray();
        for (AreaGravityField field : AREA_FIELDS) {
            if (field.clientSynced) {
                continue;
            }
            JsonObject area = new JsonObject();
            area.addProperty("id", field.id.toString());
            area.addProperty("world", field.world.location().toString());
            area.addProperty("x", field.center.getX());
            area.addProperty("y", field.center.getY());
            area.addProperty("z", field.center.getZ());
            area.addProperty("radius", field.spec.sizeX());
            area.addProperty("height", field.spec.sizeY());
            area.addProperty("shape", field.spec.shape().ordinal());
            area.addProperty("half", field.spec.half().ordinal());
            area.addProperty("sizeX", field.spec.sizeX());
            area.addProperty("sizeY", field.spec.sizeY());
            area.addProperty("sizeZ", field.spec.sizeZ());
            area.addProperty("ticks", field.ticks);
            area.addProperty("gravity", field.gravity);
            areas.add(area);
        }
        root.add("areas", areas);

        Path path = areaSavePath(server);
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path)) {
                writer.write(root.toString());
            }
        } catch (IOException ignored) {
            // The active areas remain in memory even if disk persistence fails.
        }
    }

    private static Path areaSavePath(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("monvhua_gravity_areas.json");
    }

    private static void tickInvertedServerPlayerStates(ServerLevel world) {
        for (ServerPlayer player : world.players()) {
            if (shouldIgnoreInvertedPull(player)) {
                resetInvertedPlayerState(player);
                continue;
            }
            if (isInInvertedArea(player)) {
                SERVER_INVERTED_PLAYER_STATES.computeIfAbsent(player.getUUID(), uuid -> new InvertedPlayerState());
                player.setNoGravity(true);
                player.fallDistance = 0.0D;
            } else {
                resetInvertedPlayerIfInactive(player);
            }
        }
    }

    public static boolean cancelServerInvertedTravel(Entity entity) {
        if (entity != null && SELF_FORCE_MOTIONS.containsKey(entity.getUUID())) {
            entity.setNoGravity(false);
            return false;
        }
        if (isRecoveringDirectedPlayer(entity)) {
            tickClientDirectedRecovery(entity);
            entity.setNoGravity(false);
            return false;
        }
        if (shouldIgnoreInvertedPull(entity)) {
            resetInvertedPlayerState(entity);
            return false;
        }
        if (clearSurfaceGravityIfNotMainHand(entity)) {
            return false;
        }
        clearNormalSurfaceGravityState(entity);
        if (hasNonNormalSurfaceGravity(entity)) {
            entity.setNoGravity(true);
            entity.fallDistance = 0.0D;
            return true;
        }
        if (!isInInvertedArea(entity)) {
            resetInvertedPlayerIfInactive(entity);
            return false;
        }
        entity.setNoGravity(true);
        entity.fallDistance = 0.0D;
        return true;
    }

    public static boolean tickInvertedPlayer(Entity entity, Input input) {
        if (entity != null && SELF_FORCE_MOTIONS.containsKey(entity.getUUID())) {
            entity.setNoGravity(false);
            return false;
        }
        if (isRecoveringDirectedPlayer(entity)) {
            tickClientDirectedRecovery(entity);
            ENTITY_GRAVITY.remove(entity.getUUID());
            invertedPlayerStates(entity).remove(entity.getUUID());
            entity.setNoGravity(false);
            return false;
        }
        if (entity != null && input != null) {
            DirectedEntityGravity directed = ENTITY_GRAVITY.get(entity.getUUID());
            if (directed != null) {
                return tickDirectedPlayer(entity, input, directed);
            }
            if (clearSurfaceGravityIfNotMainHand(entity)) {
                return false;
            }
            Direction surfaceDirection = getSurfaceGravityDirection(entity);
            if (surfaceDirection == Direction.DOWN) {
                if (tryNormalSurfaceGravityTransfer(entity, input)) {
                    return true;
                }
                clearNormalSurfaceGravityState(entity);
                return false;
            }
            if (surfaceDirection == null && tryNormalSurfaceGravityTransfer(entity, input)) {
                return true;
            }
            if (surfaceDirection != null) {
                SurfaceGravityEngine.SurfaceState surfaceState = surfacePlayerStates(entity).computeIfAbsent(
                        entity.getUUID(),
                        uuid -> new SurfaceGravityEngine.SurfaceState(surfaceDirection, entity.getYRot(), entity.getXRot())
                );
                surfaceState.setDownDirection(surfaceDirection);
                boolean handled = SurfaceGravityEngine.tick(entity, input, surfaceState);
                Direction nextSurfaceDirection = surfaceState.downDirection();
                if (handled && nextSurfaceDirection != surfaceDirection) {
                    applySurfaceGravityTransition(entity, nextSurfaceDirection);
                }
                return handled;
            }
        }

        Map<UUID, InvertedPlayerState> stateMap = invertedPlayerStates(entity);
        if (entity == null || input == null || getInvertedAreaGravity(entity) <= 0.0D || shouldIgnoreInvertedPull(entity)) {
            if (entity != null) {
                resetInvertedPlayerState(entity);
            }
            return false;
        }

        InvertedPlayerState state = stateMap.computeIfAbsent(entity.getUUID(), uuid -> new InvertedPlayerState());
        entity.setNoGravity(true);
        entity.fallDistance = 0.0D;

        if (state.detachTicks > 0) {
            state.detachTicks--;
        }

        Vec3 velocity = entity.getDeltaMovement();
        CeilingSupport support = state.detachTicks <= 0 && velocity.y >= -0.02D ? findCeilingSupport(entity) : null;

        if (support != null) {
            recoverInvertedStandingPose(entity, input, support);
            double targetY = support.bottomY - entity.getBbHeight() - INVERTED_CEILING_EPSILON;
            double delta = targetY - entity.getY();

            if (input.jump()) {
                state.detachTicks = INVERTED_JUMP_DETACH_TICKS;
                state.attached = false;
                Vec3 acceleration = inputAcceleration(entity, input, INVERTED_AIR_ACCELERATION);
                Vec3 moveVelocity = new Vec3(velocity.x + acceleration.x, INVERTED_JUMP_SPEED, velocity.z + acceleration.z);
                moveWithoutSneakEdgeClip(entity, moveVelocity);
                velocity = new Vec3(moveVelocity.x * INVERTED_AIR_XZ_DRAG, moveVelocity.y * INVERTED_Y_DRAG, moveVelocity.z * INVERTED_AIR_XZ_DRAG);
                entity.setOnGround(false);
            } else {
                state.attached = true;
                Vec3 acceleration = inputAcceleration(entity, input, groundAcceleration(input));
                Vec3 moveVelocity = new Vec3(
                        velocity.x + acceleration.x,
                        Math.clamp(delta * 0.45D, -0.08D, 0.08D),
                        velocity.z + acceleration.z
                );
                moveAttachedToInvertedSupport(entity, moveVelocity);
                velocity = new Vec3(moveVelocity.x * INVERTED_GROUND_XZ_DRAG, 0.0D, moveVelocity.z * INVERTED_GROUND_XZ_DRAG);
                entity.setOnGround(true);
            }
        } else {
            state.attached = false;
            Vec3 acceleration = inputAcceleration(entity, input, INVERTED_AIR_ACCELERATION);
            Vec3 moveVelocity = new Vec3(
                    velocity.x + acceleration.x,
                    Math.min(velocity.y + INVERTED_GRAVITY, INVERTED_MAX_FALL_UP_SPEED),
                    velocity.z + acceleration.z
            );
            moveWithoutSneakEdgeClip(entity, moveVelocity);
            velocity = new Vec3(moveVelocity.x * INVERTED_AIR_XZ_DRAG, moveVelocity.y * INVERTED_Y_DRAG, moveVelocity.z * INVERTED_AIR_XZ_DRAG);
            entity.setOnGround(false);
        }

        entity.setDeltaMovement(velocity);
        return true;
    }

    private static boolean tickDirectedPlayer(Entity entity, Input input, DirectedEntityGravity directed) {
        if (directed == null) {
            return false;
        }
        if (!directed.world().equals(entity.level().dimension())) {
            ENTITY_GRAVITY.remove(entity.getUUID(), directed);
            finishDirectedEntityGravity(entity, directed);
            return false;
        }

        if (directed.expired() || shouldIgnoreInvertedPull(entity)) {
            ENTITY_GRAVITY.remove(entity.getUUID(), directed);
            finishDirectedEntityGravity(entity, directed);
            return false;
        }

        entity.setNoGravity(true);
        entity.fallDistance = 0.0F;

        Vec3 force = composedForce(entity, directed);
        Vec3 magicForce = directed.directedForce();
        Vec3 velocity = entity.getDeltaMovement();
        boolean grounded = entity.onGround();
        Vec3 inputForce = inputAcceleration(entity, input,
                grounded ? DIRECTED_PLAYER_GROUND_ACCELERATION : DIRECTED_PLAYER_AIR_ACCELERATION);
        Vec3 horizontalForce = new Vec3(force.x, 0.0D, force.z);
        Vec3 next = velocity.add(force).add(inputForce);

        if (input.jump() && grounded) {
            double jumpSpeed = DIRECTED_PLAYER_BASE_JUMP_SPEED
                    + Math.clamp(force.y * DIRECTED_PLAYER_JUMP_FORCE_SCALE, -0.32D, 0.82D);
            next = new Vec3(next.x, Math.max(next.y, Math.max(0.05D, jumpSpeed)), next.z);
            entity.setOnGround(false);
        }

        if (force.y > 0.0D) {
            Vec3 flightDirection = magicForce.lengthSqr() > 1.0E-8D ? magicForce.normalize() : normalizedDirection(force);
            double glideStrength = Math.clamp(force.y * 1.8D + horizontalForce.length() * 0.5D, 0.02D, 0.22D);
            Vec3 desired = flightDirection.scale(Math.clamp(0.65D + magicForce.length() * 6.0D, 0.65D, 2.15D));
            next = next.add(desired.subtract(next).scale(glideStrength));
            next = new Vec3(next.x, Math.min(next.y, DIRECTED_PLAYER_MAX_UP_SPEED), next.z);
        } else {
            next = new Vec3(next.x, Math.max(next.y, DIRECTED_PLAYER_MAX_DOWN_SPEED), next.z);
        }

        next = clampHorizontal(next, DIRECTED_PLAYER_MAX_HORIZONTAL_SPEED);
        if (entity instanceof ServerPlayer player && shouldBeginLandingRecovery(player, next)) {
            ENTITY_GRAVITY.remove(entity.getUUID(), directed);
            beginSelfForceRecovery(player, next);
            return true;
        }
        moveWithoutSneakEdgeClip(entity, next);

        double xzDrag = grounded ? 1.0D : DIRECTED_PLAYER_AIR_XZ_DRAG;
        Vec3 stored = new Vec3(next.x * xzDrag, next.y * DIRECTED_PLAYER_VERTICAL_DRAG, next.z * xzDrag);
        stored = applyGroundFriction(entity, stored);
        if (force.y > 0.0D) {
            stored = new Vec3(stored.x, Math.min(stored.y, DIRECTED_PLAYER_MAX_UP_SPEED), stored.z);
        }
        entity.setDeltaMovement(stored);

        DirectedEntityGravity ticked = directed.ticked();
        if (ticked.expired()) {
            ENTITY_GRAVITY.remove(entity.getUUID(), directed);
            finishDirectedEntityGravity(entity, directed);
        } else {
            ENTITY_GRAVITY.replace(entity.getUUID(), directed, ticked);
        }
        return true;
    }

    private static void recoverInvertedStandingPose(Entity entity, Input input, CeilingSupport support) {
        if (input.shift() || !entity.hasPose(Pose.CROUCHING)) {
            return;
        }

        double standingHeight = entity.getDimensions(Pose.STANDING).height();
        if (standingHeight <= entity.getBbHeight() + 1.0E-4D) {
            return;
        }

        double targetY = support.bottomY - standingHeight - INVERTED_CEILING_EPSILON;
        AABB currentBox = entity.getBoundingBox();
        AABB standingBox = new AABB(
                currentBox.minX,
                targetY,
                currentBox.minZ,
                currentBox.maxX,
                targetY + standingHeight,
                currentBox.maxZ
        );
        if (!entity.level().noCollision(entity, standingBox)) {
            return;
        }

        entity.setPose(Pose.STANDING);
        entity.setPos(entity.getX(), targetY, entity.getZ());
    }

    private static void moveAttachedToInvertedSupport(Entity entity, Vec3 moveVelocity) {
        double requestedHorizontalSq = horizontalLengthSquared(moveVelocity);
        if (requestedHorizontalSq <= 1.0E-8D) {
            moveWithoutSneakEdgeClip(entity, moveVelocity);
            return;
        }

        double beforeX = entity.getX();
        double beforeY = entity.getY();
        double beforeZ = entity.getZ();
        moveWithoutSneakEdgeClip(entity, moveVelocity);

        double normalX = entity.getX();
        double normalY = entity.getY();
        double normalZ = entity.getZ();
        double normalHorizontalSq = horizontalDistanceSquared(beforeX, beforeZ, normalX, normalZ);
        if (normalHorizontalSq >= requestedHorizontalSq * 0.5D) {
            return;
        }

        entity.setPos(beforeX, beforeY, beforeZ);
        moveWithoutSneakEdgeClip(entity, moveVelocity.add(0.0D, -INVERTED_STEP_HEIGHT, 0.0D));
        double steppedHorizontalSq = horizontalDistanceSquared(beforeX, beforeZ, entity.getX(), entity.getZ());
        CeilingSupport steppedSupport = findCeilingSupport(entity, INVERTED_STEP_HEIGHT + INVERTED_CEILING_PROBE);
        if (steppedHorizontalSq < normalHorizontalSq
                || steppedSupport == null
                || Math.abs(steppedSupport.bottomY - entity.getBbHeight() - INVERTED_CEILING_EPSILON - entity.getY()) > INVERTED_STEP_HEIGHT * 0.5D) {
            entity.setPos(normalX, normalY, normalZ);
        } else {
            double targetY = steppedSupport.bottomY - entity.getBbHeight() - INVERTED_CEILING_EPSILON;
            entity.setPos(entity.getX(), targetY, entity.getZ());
        }
    }

    private static void moveWithoutSneakEdgeClip(Entity entity, Vec3 movement) {
        if (!entity.isShiftKeyDown()) {
            entity.move(MoverType.SELF, movement);
            return;
        }

        entity.setShiftKeyDown(false);
        try {
            entity.move(MoverType.SELF, movement);
        } finally {
            entity.setShiftKeyDown(true);
        }
    }

    private static double horizontalLengthSquared(Vec3 velocity) {
        return velocity.x * velocity.x + velocity.z * velocity.z;
    }

    private static double horizontalDistanceSquared(double fromX, double fromZ, double toX, double toZ) {
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        return dx * dx + dz * dz;
    }

    public static void resetInvertedPlayerIfInactive(Entity entity) {
        tickClientDirectedRecovery(entity);
        clearNormalSurfaceGravityState(entity);
        if (hasNonNormalSurfaceGravity(entity)) {
            return;
        }
        if (entity != null && !isInInvertedArea(entity)) {
            resetInvertedPlayerState(entity);
        }
    }

    private static boolean isRecoveringDirectedPlayer(Entity entity) {
        if (entity == null) {
            return false;
        }
        UUID uuid = entity.getUUID();
        return SELF_FORCE_RECOVERY_TICKS.containsKey(uuid) || CLIENT_DIRECTED_RECOVERY_TICKS.containsKey(uuid);
    }

    private static void tickClientDirectedRecovery(Entity entity) {
        if (entity == null || !entity.level().isClientSide()) {
            return;
        }
        UUID uuid = entity.getUUID();
        Integer ticks = CLIENT_DIRECTED_RECOVERY_TICKS.get(uuid);
        if (ticks == null) {
            return;
        }
        ENTITY_GRAVITY.remove(uuid);
        CLIENT_INVERTED_PLAYER_STATES.remove(uuid);
        entity.setNoGravity(false);
        Vec3 velocity = entity.getDeltaMovement();
        double recoveryY = Math.clamp(velocity.y, -0.08D, -0.04D);
        if (Math.abs(recoveryY - velocity.y) > 1.0E-5D) {
            entity.setDeltaMovement(velocity.x * 0.65D, recoveryY, velocity.z * 0.65D);
        }
        if (ticks <= 1 || entity.onGround()) {
            CLIENT_DIRECTED_RECOVERY_TICKS.remove(uuid);
        } else {
            CLIENT_DIRECTED_RECOVERY_TICKS.put(uuid, ticks - 1);
        }
    }

    private static void resetInvertedPlayerState(Entity entity) {
        InvertedPlayerState removed = invertedPlayerStates(entity).remove(entity.getUUID());
        if (removed == null) {
            return;
        }

        entity.setNoGravity(false);
        entity.fallDistance = 0.0D;

        Vec3 velocity = entity.getDeltaMovement();
        if (velocity.y > 0.0D) {
            entity.setDeltaMovement(velocity.x, 0.0D, velocity.z);
        }
    }

    private static boolean hasSurfaceGravity(Entity entity) {
        return entity != null && surfaceGravityPlayers(entity).containsKey(entity.getUUID());
    }

    public static boolean hasNonNormalSurfaceGravity(Entity entity) {
        Direction direction = getSurfaceGravityDirection(entity);
        return direction != null && direction != Direction.DOWN;
    }

    private static boolean tryNormalSurfaceGravityTransfer(Entity entity, Input input) {
        if (entity == null || input == null || !isSurfaceLogicMode(entity) || !isMainHandHoldingGravityWand(entity)) {
            return false;
        }
        SurfaceGravityBasis.LocalView localView = SurfaceGravityBasis.localView(Direction.DOWN, entity.getViewVector(1.0F));
        SurfaceGravityEngine.SurfaceState state = surfacePlayerStates(entity).computeIfAbsent(
                entity.getUUID(),
                uuid -> new SurfaceGravityEngine.SurfaceState(Direction.DOWN, localView.yaw(), localView.pitch())
        );
        state.setLook(localView.yaw(), localView.pitch());
        state.setDownDirection(Direction.DOWN);
        if (!SurfaceGravityEngine.tryEdgeTransferFromNormalGravity(entity, input, state) || state.downDirection() == Direction.DOWN) {
            surfacePlayerStates(entity).remove(entity.getUUID(), state);
            return false;
        }
        applySurfaceGravityTransition(entity, state.downDirection());
        return true;
    }

    private static boolean isMainHandHoldingGravityWand(Entity entity) {
        return entity instanceof Player player
                && player.getMainHandItem().getItem() == GravityItems.GRAVITY_WAND;
    }

    private static boolean clearSurfaceGravityIfNotMainHand(Entity entity) {
        if (entity == null || getStoredSurfaceGravityDirection(entity) == null || isMainHandHoldingGravityWand(entity)) {
            return false;
        }
        if (entity.level().isClientSide()) {
            clearClientSurfaceGravity(entity);
        } else if (entity instanceof ServerPlayer player) {
            clearSurfaceGravity(player);
        } else {
            surfaceGravityPlayers(entity).remove(entity.getUUID());
            surfacePlayerStates(entity).remove(entity.getUUID());
            entity.setNoGravity(false);
            SurfaceGravityCollision.restoreVanillaBox(entity);
        }
        return true;
    }

    private static boolean clearNormalSurfaceGravityState(Entity entity) {
        if (entity == null || getStoredSurfaceGravityDirection(entity) != Direction.DOWN) {
            return false;
        }
        surfaceGravityPlayers(entity).remove(entity.getUUID());
        surfacePlayerStates(entity).remove(entity.getUUID());
        entity.setNoGravity(false);
        SurfaceGravityCollision.restoreVanillaBox(entity);
        if (!entity.level().isClientSide() && entity instanceof ServerPlayer player) {
            syncSurfaceGravity(player);
        }
        return true;
    }

    private static void initializeNormalSurfaceGravity(Entity entity) {
        if (!isSurfaceLogicMode(entity)
                || !isMainHandHoldingGravityWand(entity)
                || entity.isInWater()
                || entity.isInLava()
                || entity.isPassenger()
                || entity instanceof Player player && player.getAbilities().flying) {
            return;
        }
        Vec3 worldLook = entity.getViewVector(1.0F);
        SurfaceGravityBasis.LocalView localView = SurfaceGravityBasis.localView(Direction.DOWN, worldLook);
        surfaceGravityPlayers(entity).put(entity.getUUID(), Direction.DOWN);
        SurfaceGravityEngine.SurfaceState state = surfacePlayerStates(entity).computeIfAbsent(
                entity.getUUID(),
                uuid -> new SurfaceGravityEngine.SurfaceState(Direction.DOWN, localView.yaw(), localView.pitch())
        );
        state.setLook(localView.yaw(), localView.pitch());
        state.setDownDirection(Direction.DOWN);
        if (!entity.level().isClientSide() && entity instanceof ServerPlayer player) {
            syncSurfaceGravity(player);
        }
    }

    public static void clearClientSurfaceGravity(Entity entity) {
        if (entity == null) {
            return;
        }
        Direction oldDirection = CLIENT_SURFACE_GRAVITY_PLAYERS.get(entity.getUUID());
        Vec3 oldEye = oldDirection == null ? null : SurfaceGravityCollision.eyePosFromBox(entity, oldDirection, entity.getBoundingBox());
        CLIENT_SURFACE_GRAVITY_PLAYERS.remove(entity.getUUID());
        CLIENT_SURFACE_PLAYER_STATES.remove(entity.getUUID());
        entity.setNoGravity(false);
        entity.fallDistance = 0.0F;
        if (oldEye != null) {
            SurfaceGravityCollision.moveKeepingEye(entity, Direction.DOWN, oldEye);
        } else {
            SurfaceGravityCollision.restoreVanillaBox(entity);
        }
    }

    private static void resetInvertedPlayersOutsideAreas(ServerLevel world) {
        for (ServerPlayer player : world.players()) {
            resetInvertedPlayerIfInactive(player);
        }
    }

    private static double groundAcceleration(Input input) {
        if (input.shift()) {
            return INVERTED_SNEAK_ACCELERATION;
        }
        if (input.sprint()) {
            return INVERTED_SPRINT_ACCELERATION;
        }
        return INVERTED_WALK_ACCELERATION;
    }

    private static Vec3 inputAcceleration(Entity entity, Input input, double acceleration) {
        double forwardAmount = (input.forward() ? 1.0D : 0.0D) - (input.backward() ? 1.0D : 0.0D);
        double sideAmount = (input.right() ? 1.0D : 0.0D) - (input.left() ? 1.0D : 0.0D);
        if (forwardAmount == 0.0D && sideAmount == 0.0D) {
            return Vec3.ZERO;
        }

        double yaw = Math.toRadians(entity.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
        Vec3 right = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw));
        Vec3 movement = forward.scale(forwardAmount).add(right.scale(sideAmount));
        if (movement.lengthSqr() > 1.0D) {
            movement = movement.normalize();
        }
        return movement.scale(acceleration);
    }

    private static CeilingSupport findCeilingSupport(Entity entity) {
        return findCeilingSupport(entity, INVERTED_CEILING_PROBE);
    }

    private static CeilingSupport findCeilingSupport(Entity entity, double verticalReach) {
        AABB box = entity.getBoundingBox();
        int minBlockY = (int) Math.floor(box.maxY - INVERTED_CEILING_PROBE);
        int maxBlockY = (int) Math.floor(box.maxY + verticalReach + INVERTED_CEILING_PROBE);
        double[][] samples = new double[][] {
                {entity.getX(), entity.getZ()},
                {box.minX + 0.05D, box.minZ + 0.05D},
                {box.minX + 0.05D, box.maxZ - 0.05D},
                {box.maxX - 0.05D, box.minZ + 0.05D},
                {box.maxX - 0.05D, box.maxZ - 0.05D}
        };

        CeilingSupport closest = null;
        double closestGap = Double.MAX_VALUE;
        for (double[] sample : samples) {
            for (int blockY = minBlockY; blockY <= maxBlockY; blockY++) {
                BlockPos pos = BlockPos.containing(sample[0], blockY, sample[1]);
                CeilingSupport support = findCeilingSupportAt(entity, pos, sample[0], sample[1]);
                if (support == null) {
                    continue;
                }

                double gap = support.bottomY - box.maxY;
                if (gap < -INVERTED_CEILING_PROBE || gap > verticalReach + INVERTED_CEILING_PROBE) {
                    continue;
                }
                if (gap < closestGap) {
                    closest = support;
                    closestGap = gap;
                }
            }
        }
        return closest;
    }

    private static CeilingSupport findCeilingSupportAt(Entity entity, BlockPos pos, double sampleX, double sampleZ) {
        BlockState state = entity.level().getBlockState(pos);
        if (state.isAir()) {
            return null;
        }

        VoxelShape shape = state.getCollisionShape(entity.level(), pos, CollisionContext.of(entity));
        if (shape.isEmpty()) {
            return null;
        }

        double localX = sampleX - pos.getX();
        double localZ = sampleZ - pos.getZ();
        for (AABB bounds : shape.toAabbs()) {
            if (localX >= bounds.minX - INVERTED_CEILING_PROBE
                    && localX <= bounds.maxX + INVERTED_CEILING_PROBE
                    && localZ >= bounds.minZ - INVERTED_CEILING_PROBE
                    && localZ <= bounds.maxZ + INVERTED_CEILING_PROBE) {
                return new CeilingSupport(pos.getY() + bounds.minY);
            }
        }
        return null;
    }

    public static boolean isInInvertedArea(Entity entity) {
        return getInvertedAreaGravity(entity) > 0.0D;
    }

    public static boolean isInInvertedArea(ResourceKey<Level> world, Vec3 pos) {
        return getInvertedAreaGravity(world, pos) > 0.0D;
    }

    public static Vec3 areaTopCenter(BlockPos center) {
        return new Vec3(center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D);
    }

    public static boolean isInvertedWalking(Entity entity) {
        InvertedPlayerState state = entity == null ? null : invertedPlayerStates(entity).get(entity.getUUID());
        return state != null && state.attached;
    }

    private static boolean shouldIgnoreInvertedPull(Entity entity) {
        return entity instanceof Player player && player.getAbilities().instabuild && player.getAbilities().flying;
    }

    public static Vec3 correctInvertedFlyingMovementInput(Entity entity, Vec3 movementInput) {
        if (movementInput == null || !isInInvertedArea(entity) || !isFlyingPlayer(entity)) {
            return movementInput;
        }
        return new Vec3(-movementInput.x, movementInput.y, movementInput.z);
    }

    private static boolean isFlyingPlayer(Entity entity) {
        return entity instanceof Player player && player.getAbilities().flying;
    }

    private static Map<UUID, InvertedPlayerState> invertedPlayerStates(Entity entity) {
        return entity != null && entity.level().isClientSide() ? CLIENT_INVERTED_PLAYER_STATES : SERVER_INVERTED_PLAYER_STATES;
    }

    private static Map<UUID, SurfaceGravityEngine.SurfaceState> surfacePlayerStates(Entity entity) {
        return entity != null && entity.level().isClientSide() ? CLIENT_SURFACE_PLAYER_STATES : SERVER_SURFACE_PLAYER_STATES;
    }

    private static void broadcastAreaGravity(ServerLevel world, AreaGravityField field) {
        GravityPackets.AreaGravityS2C packet = areaPacket(field);
        double trackingDistanceSq = (field.maxExtent() + 96.0D) * (field.maxExtent() + 96.0D);
        for (ServerPlayer target : world.players()) {
            if (target.distanceToSqr(areaTopCenter(field.center)) <= trackingDistanceSq) {
                ServerPlayNetworking.send(target, packet);
            }
        }
    }

    private static GravityPackets.AreaGravityS2C areaPacket(AreaGravityField field) {
        return new GravityPackets.AreaGravityS2C(
                field.id,
                field.center,
                field.spec.shape().ordinal(),
                field.spec.half().ordinal(),
                field.spec.sizeX(),
                field.spec.sizeY(),
                field.spec.sizeZ(),
                field.ticks,
                field.gravity
        );
    }

    private static void broadcastClearAreaGravity(ServerLevel world, AreaGravityField field, boolean all) {
        GravityPackets.ClearAreaGravityS2C packet = new GravityPackets.ClearAreaGravityS2C(field.id, field.center, field.maxExtent(), all);
        for (ServerPlayer target : world.players()) {
            ServerPlayNetworking.send(target, packet);
        }
    }

    private static void broadcastClearAllAreaGravity(ServerLevel world) {
        GravityPackets.ClearAreaGravityS2C packet = new GravityPackets.ClearAreaGravityS2C(new UUID(0L, 0L), BlockPos.ZERO, 0, true);
        for (ServerPlayer target : world.players()) {
            ServerPlayNetworking.send(target, packet);
        }
    }

    public static boolean shouldSuppressVanillaGravity(Entity entity) {
        DirectedEntityGravity directed = ENTITY_GRAVITY.get(entity.getUUID());
        return hasNonNormalSurfaceGravity(entity) && !shouldIgnoreInvertedPull(entity)
                || directed != null && !directed.expired() && directed.world().equals(entity.level().dimension())
                || isInInvertedArea(entity) && !shouldIgnoreInvertedPull(entity);
    }

    public static void addClientSyncedAreaGravity(UUID id, ResourceKey<Level> world, BlockPos center, GravityAreaSpec spec, int ticks, double gravity) {
        AREA_FIELDS.removeIf(field -> field.clientSynced && field.id.equals(id));
        AREA_FIELDS.add(new AreaGravityField(id, world, center.immutable(), spec, ticks, gravity, true));
    }

    public static void clearClientSyncedAreaGravity(UUID id, ResourceKey<Level> world, boolean all) {
        for (AreaGravityField field : AREA_FIELDS) {
            if (!field.clientSynced || !field.world.equals(world)) {
                continue;
            }
            if (all || field.id.equals(id)) {
                AREA_FIELDS.remove(field);
            }
        }
    }

    public static void tickClientSyncedAreaGravity() {
        for (AreaGravityField field : AREA_FIELDS) {
            if (!field.clientSynced) {
                continue;
            }
            if (field.ticks == INFINITE_AREA_TICKS) {
                continue;
            }
            field.ticks--;
            if (field.ticks <= 0) {
                AREA_FIELDS.remove(field);
            }
        }
    }

    public static List<AreaGravityView> getClientAreaGravityViews(ResourceKey<Level> world) {
        List<AreaGravityView> views = new java.util.ArrayList<>();
        for (AreaGravityField field : AREA_FIELDS) {
            if (field.clientSynced && field.world.equals(world)) {
                views.add(new AreaGravityView(field.id, field.center, field.spec, field.ticks));
            }
        }
        return views;
    }

    public static double getInvertedAreaGravity(Entity entity) {
        if (entity == null || entity.level() == null) {
            return 0.0D;
        }

        ResourceKey<Level> worldKey = entity.level().dimension();
        return getInvertedAreaGravity(worldKey, entity.position());
    }

    public static double getInvertedAreaGravity(ResourceKey<Level> worldKey, Vec3 pos) {
        double gravity = 0.0D;
        for (AreaGravityField field : AREA_FIELDS) {
            if (field.world.equals(worldKey) && field.contains(pos)) {
                gravity = Math.max(gravity, field.gravity);
            }
        }
        return gravity;
    }

    public static double clampGravity(double gravity) {
        return Math.clamp(gravity, MIN_GRAVITY, MAX_GRAVITY);
    }

    private static double clampGravityForStage(ServerPlayer player, double gravity) {
        double maxForce = gravityFromMultiplier(GravityConfig.getInstance().getMaxForce(gravityStage(player)));
        return Math.clamp(clampGravity(gravity), MIN_GRAVITY, Math.max(MIN_GRAVITY, maxForce));
    }

    public static double gravityFromMultiplier(double multiplier) {
        return clampGravity(Math.max(0.0D, multiplier) * WORLD_GRAVITY);
    }

    public static double gravityMultiplier(double gravity) {
        return WORLD_GRAVITY <= 0.0D ? 0.0D : clampGravity(gravity) / WORLD_GRAVITY;
    }

    public static String formatGravityMultiplier(double gravity) {
        return String.format("%.2fxG", gravityMultiplier(gravity));
    }

    public static String format(double gravity) {
        return String.format("%.3f", gravity);
    }

    private static String displayName(LaunchMode mode) {
        return mode == LaunchMode.UP ? "向上" : "向右";
    }

    private static String directionName(Direction direction) {
        return switch (direction) {
            case DOWN -> "下";
            case UP -> "上";
            case NORTH -> "北";
            case SOUTH -> "南";
            case WEST -> "西";
            case EAST -> "东";
        };
    }

    private static String describeSpec(GravityAreaSpec spec) {
        return shapeName(spec.shape())
                + "/" + halfName(spec.half())
                + " X=" + spec.sizeX()
                + " Y=" + spec.sizeY()
                + " Z=" + spec.sizeZ();
    }

    private static String shapeName(GravityAreaSpec.Shape shape) {
        return switch (shape) {
            case SPHERE -> "球体";
            case BOX -> "长方体";
            case CUBE -> "立方体";
        };
    }

    private static String halfName(GravityAreaSpec.Half half) {
        return switch (half) {
            case FULL -> "完整";
            case UPPER -> "上半";
            case LOWER -> "下半";
        };
    }

    private static int invertIslandArea(ServerLevel world, BlockPos origin) {
        int changed = 0;
        int minY = origin.getY() - ISLAND_VERTICAL_RADIUS;
        int maxY = origin.getY() + ISLAND_VERTICAL_RADIUS;
        int flags = Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE;

        for (int dx = -AREA_RADIUS; dx <= AREA_RADIUS; dx++) {
            for (int dz = -AREA_RADIUS; dz <= AREA_RADIUS; dz++) {
                if (dx * dx + dz * dz > AREA_RADIUS * AREA_RADIUS) {
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    int mirrorY = minY + maxY - y;
                    if (y > mirrorY) {
                        continue;
                    }

                    BlockPos pos = new BlockPos(origin.getX() + dx, y, origin.getZ() + dz);
                    BlockPos mirrorPos = new BlockPos(origin.getX() + dx, mirrorY, origin.getZ() + dz);
                    BlockState state = world.getBlockState(pos);
                    BlockState mirrorState = world.getBlockState(mirrorPos);
                    if (!canMirror(world, pos, state) || !canMirror(world, mirrorPos, mirrorState)) {
                        continue;
                    }

                    BlockState newState = flipVertical(mirrorState);
                    BlockState newMirrorState = flipVertical(state);
                    if (state == newState && mirrorState == newMirrorState) {
                        continue;
                    }

                    world.setBlock(pos, newState, flags);
                    if (!pos.equals(mirrorPos)) {
                        world.setBlock(mirrorPos, newMirrorState, flags);
                    }
                    changed += pos.equals(mirrorPos) ? 1 : 2;
                }
            }
        }
        return changed;
    }

    private static boolean canMirror(ServerLevel world, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return true;
        }
        if (isGravityImmune(state) || !state.getFluidState().isEmpty() || state.getDestroySpeed(world, pos) < 0) {
            return false;
        }
        return world.getBlockEntity(pos) == null;
    }

    private static BlockState flipVertical(BlockState state) {
        if (state.isAir()) {
            return state;
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            Direction facing = state.getValue(BlockStateProperties.FACING);
            if (facing.getAxis() == Direction.Axis.Y) {
                state = state.setValue(BlockStateProperties.FACING, facing.getOpposite());
            }
        }
        if (state.hasProperty(BlockStateProperties.VERTICAL_DIRECTION)) {
            state = state.setValue(BlockStateProperties.VERTICAL_DIRECTION, state.getValue(BlockStateProperties.VERTICAL_DIRECTION).getOpposite());
        }
        if (state.hasProperty(BlockStateProperties.HALF)) {
            state = state.setValue(BlockStateProperties.HALF, state.getValue(BlockStateProperties.HALF) == Half.TOP ? Half.BOTTOM : Half.TOP);
        }
        if (state.hasProperty(BlockStateProperties.SLAB_TYPE)) {
            SlabType slab = state.getValue(BlockStateProperties.SLAB_TYPE);
            if (slab == SlabType.TOP) {
                state = state.setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM);
            } else if (slab == SlabType.BOTTOM) {
                state = state.setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP);
            }
        }
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            state = state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
                    state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
        }
        if (state.hasProperty(BlockStateProperties.UP) && state.hasProperty(BlockStateProperties.DOWN)) {
            boolean up = state.getValue(BlockStateProperties.UP);
            boolean down = state.getValue(BlockStateProperties.DOWN);
            state = state.setValue(BlockStateProperties.UP, down).setValue(BlockStateProperties.DOWN, up);
        }
        return state;
    }

    private static final class AreaGravityField {
        private final UUID id;
        private final ResourceKey<Level> world;
        private final BlockPos center;
        private final GravityAreaSpec spec;
        private final double gravity;
        private final boolean clientSynced;
        private int ticks;

        private AreaGravityField(UUID id, ResourceKey<Level> world, BlockPos center, GravityAreaSpec spec, int ticks, double gravity, boolean clientSynced) {
            this.id = id == null ? UUID.randomUUID() : id;
            this.world = world;
            this.center = center.immutable();
            this.spec = spec == null ? GravityAreaSpec.legacy(AREA_RADIUS, DEFAULT_AREA_HEIGHT) : spec;
            this.ticks = ticks;
            this.gravity = gravity;
            this.clientSynced = clientSynced;
        }

        private boolean contains(Vec3 pos) {
            return this.spec.contains(this.center, pos);
        }

        private int maxExtent() {
            return this.spec.maxExtent();
        }
    }

    private static final class InvertedPlayerState {
        private boolean attached;
        private int detachTicks;
    }

    private record CeilingSupport(double bottomY) {
    }

    public record SurfaceView(Direction downDirection, float localYaw, float localPitch) {
    }

}
