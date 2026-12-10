package com.kuilunfuzhe.monvhua.features.evil_eyes.server;

import com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes;
import com.kuilunfuzhe.monvhua.features.evil_eyes.ViewingModeBlocker;
import com.kuilunfuzhe.monvhua.features.evil_eyes.WallEyeSurface;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.WallEyeHighlightS2C;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.WallEyeInteractC2S;
import com.kuilunfuzhe.monvhua.network.evil_eyes.WallEyePackets;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

public final class WallEyeManager {
    private static final int WATCH_LIMIT = 1200;
    public static final int WATCH_CHUNK_RADIUS = 2;
    private static final TicketType WATCH_TICKET = new TicketType(1300, false, TicketType.TicketUse.LOADING);
    private static final int LOST_TARGET_GRACE = 30;
    private static final double BROADCAST_RANGE_SQ = 64 * 64;
    private static final Map<UUID, List<Pair>> PAIRS = new HashMap<>();
    private static final Map<UUID, Watch> WATCHES = new HashMap<>();
    private static final Map<UUID, Map<UUID, WallEyePackets.Visible>> SENT = new HashMap<>();
    private static final Map<UUID, Set<UUID>> HIGHLIGHTS = new HashMap<>();
    private static final Map<ViewChunk, Integer> VIEW_TICKETS = new HashMap<>();
    private static WallEyeSettings settings;

    private WallEyeManager() {}

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(WallEyeInteractC2S.ID,
                (packet, context) -> interact(context.player(), packet.eyeId()));
        ServerPlayNetworking.registerGlobalReceiver(WallEyePackets.Ready.ID,
                (packet, context) -> ready(context.player(), packet));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.getPlayer().getUUID();
            Watch watch = WATCHES.remove(id);
            if (watch != null) releaseTicket(watch);
            PAIRS.remove(id);
            SENT.remove(id);
            HIGHLIGHTS.remove(id);
        });
        ServerLifecycleEvents.SERVER_STARTING.register(server -> settings = WallEyeSettings.load());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PAIRS.clear();
            WATCHES.clear();
            SENT.clear();
            HIGHLIGHTS.clear();
            VIEW_TICKETS.clear();
        });
    }

    public static boolean busy(ServerPlayer player) {
        return WATCHES.containsKey(player.getUUID());
    }

    public static Vec3 trackingPosition(ServerPlayer player) {
        Watch watch = WATCHES.get(player.getUUID());
        return watch != null && watch.viewer == player && watch.pair.world == player.level()
                ? watch.destination.surface.camera() : null;
    }

    public static boolean stopWatch(ServerPlayer player) {
        Watch watch = WATCHES.remove(player.getUUID());
        if (watch == null) return false;
        releaseTicket(watch);
        if (watch.active) {
            watch.entry.used = true;
            CameraWatchManager.stopWatching(player, player.getServer());
            message(player, "墙眼观看结束");
        }
        player.level().getChunkSource().move(player);
        return true;
    }

    public static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        var players = server.getPlayerList();
        for (var entry : List.copyOf(WATCHES.entrySet())) {
            ServerPlayer player = players.getPlayer(entry.getKey());
            Watch watch = entry.getValue();
            if (player != watch.viewer) {
                WATCHES.remove(entry.getKey());
                releaseTicket(watch);
                if (watch.active) watch.entry.used = true;
            } else if (!eligible(player) || player.level() != watch.pair.world
                    || !valid(watch.pair.world, watch.destination.surface)
                    || now >= watch.deadline || watch.active && (System.nanoTime() - watch.watchEndsAt >= 0
                    || !CameraWatchManager.isWatchingFixed(player))) {
                stopWatch(player);
            }
        }
        int probeInterval = settings.detectionIntervalTicks();
        if (now % probeInterval != 0) return;

        PAIRS.entrySet().removeIf(entry -> players.getPlayer(entry.getKey()) == null);
        SENT.keySet().removeIf(id -> players.getPlayer(id) == null);
        HIGHLIGHTS.keySet().removeIf(id -> players.getPlayer(id) == null);
        for (ServerPlayer owner : players.getPlayers()) {
            UUID id = owner.getUUID();
            Set<UUID> detected = new HashSet<>();
            if (eligible(owner)) {
                List<Pair> pairs = PAIRS.computeIfAbsent(id, key -> new ArrayList<>());
                Watch watch = WATCHES.get(id);
                pairs.removeIf(pair -> pair.world != owner.level() || pair.first.used && pair.second.used
                        || (watch == null || watch.pair != pair) && !available(pair, now));
                if (!busy(owner) && pairs.size() < settings.maxPairs()
                        && Math.floorMod(now + id.hashCode(), settings.generationIntervalTicks()) < probeInterval) {
                    Pair pair = generate(owner, now);
                    if (pair != null) pairs.add(pair);
                }
                boolean enhanced = Evil_Eyes.getRawMonvhuaScore(owner) > 90;
                for (Pair pair : pairs) {
                    if (enhanced) {
                        track(owner, pair, now, watch == null || watch.pair != pair, detected);
                    } else {
                        pair.clearTarget();
                    }
                }
            } else {
                PAIRS.remove(id);
            }
            syncHighlights(owner, detected);
        }
        for (ServerPlayer player : players.getPlayers()) syncVisible(player);
    }

    private static boolean eligible(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.getTags().contains("Silenced")
                && Evil_Eyes.hasClairvoyanceItem(player);
    }

    private static boolean available(Pair pair, int now) {
        return now < pair.expiry && valid(pair.world, pair.first.surface) && valid(pair.world, pair.second.surface);
    }

    private static Pair generate(ServerPlayer owner, int now) {
        ServerLevel world = owner.level();
        BlockPos origin = owner.blockPosition();
        WallEyeSurface first = sample(world, origin, settings.generationMinDistance(),
                settings.generationMaxDistance(), 12, 80, surface -> free(world, surface));
        if (first == null) return null;
        WallEyeSurface second = sample(world, first.block(), settings.pairMinDistance(), settings.pairMaxDistance(), 8, 80, surface -> {
            double separation = first.center().distanceToSqr(surface.center());
            double ownerDistance = owner.position().distanceToSqr(surface.center());
            return free(world, surface) && separation >= squared(settings.pairMinDistance())
                    && separation <= squared(settings.pairMaxDistance()) && ownerDistance <= squared(settings.generationMaxDistance());
        });
        return second == null ? null : new Pair(world, first, second, now + settings.pairLifetimeSeconds() * 20);
    }

    private static WallEyeSurface sample(ServerLevel world, BlockPos center, int inner, int outer, int vertical, int attempts,
                                        Predicate<WallEyeSurface> accept) {
        Direction[] faces = Direction.values();
        for (int attempt = 0; attempt < attempts; attempt++) {
            int dx = world.random.nextInt(2 * outer + 1) - outer;
            int dz = world.random.nextInt(2 * outer + 1) - outer;
            int distance = dx * dx + dz * dz;
            if (distance < inner * inner || distance > outer * outer) continue;
            BlockPos block = center.offset(dx, world.random.nextInt(2 * vertical + 1) - vertical, dz);
            int offset = world.random.nextInt(faces.length);
            for (int step = 0; step < faces.length; step++) {
                WallEyeSurface surface = new WallEyeSurface(block, faces[(offset + step) % faces.length]);
                if (valid(world, surface) && accept.test(surface)) return surface;
            }
        }
        return null;
    }

    private static boolean valid(ServerLevel world, WallEyeSurface surface) {
        BlockPos block = surface.block();
        BlockPos front = block.relative(surface.face());
        if (world.isOutsideBuildHeight(block) || world.isOutsideBuildHeight(front)
                || !world.getWorldBorder().isWithinBounds(front) || !loaded(world, block) || !loaded(world, front)) return false;
        return world.getBlockState(block).isCollisionShapeFullBlock(world, block)
                && world.getBlockState(front).isAir();
    }

    private static boolean loaded(ServerLevel world, BlockPos block) {
        return world.getChunkSource().getChunkNow(block.getX() >> 4, block.getZ() >> 4) != null;
    }

    private static boolean free(ServerLevel world, WallEyeSurface surface) {
        for (List<Pair> pairs : PAIRS.values()) {
            for (Pair pair : pairs) {
                if (pair.world == world && (pair.first.surface.equals(surface) || pair.second.surface.equals(surface))) return false;
            }
        }
        return true;
    }

    private static void interact(ServerPlayer player, UUID eyeId) {
        if (!eligible(player) || busy(player) || ViewingModeBlocker.isViewing(player)
                || !ServerPlayNetworking.canSend(player, WallEyePackets.Prepare.ID)) return;
        int now = player.getServer().getTickCount();
        for (Pair pair : PAIRS.getOrDefault(player.getUUID(), List.of())) {
            Eye eye = pair.first.id.equals(eyeId) ? pair.first : pair.second.id.equals(eyeId) ? pair.second : null;
            if (eye == null || eye.used || pair.world != player.level() || !available(pair, now) || !aimsAt(player, eye)) continue;
            Eye destination = eye == pair.first ? pair.second : pair.first;
            Watch watch = new Watch(player, pair, eye, destination, UUID.randomUUID(), now + 80);
            WATCHES.put(player.getUUID(), watch);
            VIEW_TICKETS.merge(watch.chunk, 1, Integer::sum);
            watch.chunk.world.getChunkSource().addTicketWithRadius(WATCH_TICKET, watch.chunk.pos, WATCH_CHUNK_RADIUS + 1);
            player.level().getChunkSource().move(player);
            ServerPlayNetworking.send(player, new WallEyePackets.Prepare(watch.request,
                    pair.world.dimension().location(), destination.surface.camera()));
            return;
        }
    }

    private static void releaseTicket(Watch watch) {
        Integer remaining = VIEW_TICKETS.computeIfPresent(watch.chunk, (chunk, count) -> count == 1 ? null : count - 1);
        if (remaining == null) {
            watch.chunk.world.getChunkSource().removeTicketWithRadius(WATCH_TICKET, watch.chunk.pos, WATCH_CHUNK_RADIUS + 1);
        }
    }

    private static boolean aimsAt(ServerPlayer player, Eye eye) {
        HitResult hit = player.pick(player.blockInteractionRange(), 1F, false);
        return hit instanceof BlockHitResult block && eye.surface.matches(block);
    }

    private static void ready(ServerPlayer player, WallEyePackets.Ready packet) {
        Watch watch = WATCHES.get(player.getUUID());
        if (watch == null || watch.active || !watch.request.equals(packet.request())) return;
        int now = player.getServer().getTickCount();
        if (!packet.loaded() || now >= watch.deadline || !eligible(player) || player.level() != watch.pair.world
                || !available(watch.pair, now) || !aimsAt(player, watch.entry)) {
            stopWatch(player);
            message(player, "墙眼画面暂不可用");
            return;
        }
        WallEyeSurface surface = watch.destination.surface;
        Vec3 normal = surface.normal();
        Vec3 towardEntry = watch.entry.surface.center().subtract(surface.center()).normalize();
        Vec3 facing = normal.add(towardEntry.subtract(normal.scale(normal.dot(towardEntry)))).normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-facing.x, facing.z));
        float pitch = (float) -Math.toDegrees(Math.asin(facing.y));
        CameraWatchManager.startWatchingFixed(player, surface.camera(), yaw, pitch);
        player.level().getChunkSource().move(player);
        watch.active = true;
        watch.deadline = now + WATCH_LIMIT;
        watch.watchEndsAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        message(player, "正在通过墙眼观看，按潜行键退出");
    }

    private static void track(ServerPlayer owner, Pair pair, int now, boolean canMove, Set<UUID> detected) {
        ServerPlayer target = pair.target == null ? null : owner.getServer().getPlayerList().getPlayer(pair.target);
        if (target == null || target.level() != pair.world || target.distanceToSqr(owner) > BROADCAST_RANGE_SQ
                || !targetEligible(target)) {
            pair.clearTarget();
            target = null;
        }
        Eye detector = null;
        double closest = Double.POSITIVE_INFINITY;
        ServerPlayer next = null;
        for (Eye eye : List.of(pair.first, pair.second)) {
            if (eye.used || !valid(pair.world, eye.surface)) continue;
            Vec3 camera = eye.surface.camera();
            for (ServerPlayer candidate : pair.world.getEntitiesOfClass(ServerPlayer.class,
                    new net.minecraft.world.phys.AABB(camera, camera).inflate(settings.detectionRadius()),
                    p -> p != owner && targetEligible(p))) {
                if (!detects(pair.world, eye.surface, candidate)) continue;
                detected.add(candidate.getUUID());
                double distance = camera.distanceToSqr(candidate.getEyePosition());
                if (target == null && distance < closest) {
                    closest = distance;
                    detector = eye;
                    next = candidate;
                }
            }
        }
        if (next != null) {
            target = next;
            pair.target = target.getUUID();
            pair.tracker = detector;
            pair.lastSeen = now;
        }
        if (target == null) return;
        if (pair.tracker.used || now - pair.lastSeen > LOST_TARGET_GRACE) {
            pair.clearTarget();
            return;
        }

        boolean visible = detects(pair.world, pair.tracker.surface, target);
        if (visible) {
            pair.lastSeen = now;
            recordPath(pair, target.blockPosition());
        }
        if (!canMove || visible || now < pair.nextMove || pair.path.isEmpty()) return;
        pair.nextMove = now + settings.moveCooldownTicks();
        ServerPlayer tracked = target;
        for (BlockPos past : pair.path) {
            WallEyeSurface nextSurface = sample(pair.world, past, 0, 3, 2, 12, surface ->
                    free(pair.world, surface) && detects(pair.world, surface, tracked));
            if (nextSurface == null) continue;
            pair.tracker.surface = nextSurface;
            pair.lastSeen = now;
            recordPath(pair, target.blockPosition());
            detected.add(target.getUUID());
            return;
        }
    }

    private static void recordPath(Pair pair, BlockPos point) {
        if (point.equals(pair.path.peekFirst())) return;
        pair.path.addFirst(point);
        if (pair.path.size() > 8) pair.path.removeLast();
    }

    private static boolean targetEligible(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.getTags().contains("eye_ignore");
    }

    private static boolean detects(ServerLevel world, WallEyeSurface surface, ServerPlayer target) {
        Vec3 camera = surface.camera();
        Vec3 direction = target.getEyePosition().subtract(camera);
        return direction.lengthSqr() <= squared(settings.detectionRadius()) && direction.dot(surface.normal()) > 0
                && loadedBetween(world, camera, target.getEyePosition())
                && world.clip(new ClipContext(camera, target.getEyePosition(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, target)).getType() == HitResult.Type.MISS;
    }

    private static boolean loadedBetween(ServerLevel world, Vec3 from, Vec3 to) {
        BlockPos first = BlockPos.containing(from);
        BlockPos last = BlockPos.containing(to);
        for (int x = Math.min(first.getX(), last.getX()) >> 4; x <= Math.max(first.getX(), last.getX()) >> 4; x++) {
            for (int z = Math.min(first.getZ(), last.getZ()) >> 4; z <= Math.max(first.getZ(), last.getZ()) >> 4; z++) {
                if (world.getChunkSource().getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }

    private static int squared(int value) {
        return value * value;
    }

    private static void syncVisible(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, WallEyePackets.Visible.ID)) return;
        Map<UUID, WallEyePackets.Visible> next = new HashMap<>();
        for (List<Pair> pairs : PAIRS.values()) {
            for (Pair pair : pairs) {
                if (pair.world != player.level()) continue;
                for (Eye eye : List.of(pair.first, pair.second)) {
                    if (!eye.used && player.distanceToSqr(eye.surface.center()) <= BROADCAST_RANGE_SQ) {
                        next.put(eye.id, new WallEyePackets.Visible(pair.world.dimension().location(), eye.id, eye.surface));
                    }
                }
            }
        }
        Map<UUID, WallEyePackets.Visible> old = SENT.put(player.getUUID(), next);
        if (old == null) old = Map.of();
        for (var entry : next.entrySet()) {
            if (!entry.getValue().equals(old.get(entry.getKey()))) ServerPlayNetworking.send(player, entry.getValue());
        }
        for (var entry : old.entrySet()) {
            if (!next.containsKey(entry.getKey())) ServerPlayNetworking.send(player,
                    new WallEyePackets.Visible(entry.getValue().dimension(), entry.getKey(), null));
        }
    }

    private static void syncHighlights(ServerPlayer player, Set<UUID> next) {
        if (!ServerPlayNetworking.canSend(player, WallEyeHighlightS2C.ID)) return;
        Set<UUID> old = HIGHLIGHTS.getOrDefault(player.getUUID(), Set.of());
        for (UUID id : next) if (!old.contains(id)) ServerPlayNetworking.send(player, new WallEyeHighlightS2C(id, true));
        for (UUID id : old) if (!next.contains(id)) ServerPlayNetworking.send(player, new WallEyeHighlightS2C(id, false));
        if (next.isEmpty()) HIGHLIGHTS.remove(player.getUUID());
        else HIGHLIGHTS.put(player.getUUID(), next);
    }

    private static void message(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    private static final class Eye {
        final UUID id = UUID.randomUUID();
        WallEyeSurface surface;
        boolean used;

        Eye(WallEyeSurface surface) { this.surface = surface; }
    }

    private static final class Pair {
        final ServerLevel world;
        final Eye first;
        final Eye second;
        final int expiry;
        final Deque<BlockPos> path = new ArrayDeque<>();
        UUID target;
        Eye tracker;
        int lastSeen;
        int nextMove;

        Pair(ServerLevel world, WallEyeSurface first, WallEyeSurface second, int expiry) {
            this.world = world;
            this.first = new Eye(first);
            this.second = new Eye(second);
            this.expiry = expiry;
        }

        void clearTarget() {
            target = null;
            tracker = null;
            path.clear();
        }
    }

    private static final class Watch {
        final ServerPlayer viewer;
        final Pair pair;
        final Eye entry;
        final Eye destination;
        final UUID request;
        final ViewChunk chunk;
        int deadline;
        long watchEndsAt;
        boolean active;

        Watch(ServerPlayer viewer, Pair pair, Eye entry, Eye destination, UUID request, int deadline) {
            this.viewer = viewer;
            this.pair = pair;
            this.entry = entry;
            this.destination = destination;
            this.request = request;
            this.chunk = new ViewChunk(pair.world, new ChunkPos(BlockPos.containing(destination.surface.camera())));
            this.deadline = deadline;
        }
    }

    private record ViewChunk(ServerLevel world, ChunkPos pos) {}
}
