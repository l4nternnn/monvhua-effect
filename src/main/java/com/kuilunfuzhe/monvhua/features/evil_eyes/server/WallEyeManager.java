package com.kuilunfuzhe.monvhua.features.evil_eyes.server;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes;
import com.kuilunfuzhe.monvhua.item.evil_eyes.ClairvoyanceItem;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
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
    private static final int PURSUIT_IDLE_LIMIT = 100;
    private static final int TRACK_STEP = 6;
    private static final int MAX_PURSUITS = 8;
    private static final int MAX_TRAIL_EYES = 16;
    private static final int MANUAL_PAIR_LIMIT = 2;
    private static final int PLACE_COOLDOWN = 20;
    private static final double BROADCAST_RANGE_SQ = 64 * 64;
    private static final Map<UUID, List<Pair>> PAIRS = new HashMap<>();
    private static final Map<UUID, Map<UUID, Pursuit>> PURSUITS = new HashMap<>();
    private static final Map<UUID, Integer> NEXT_PLACEMENT = new HashMap<>();
    private static final Map<UUID, Watch> WATCHES = new HashMap<>();
    private static final Map<UUID, Map<UUID, WallEyePackets.Visible>> SENT = new HashMap<>();
    private static final Map<UUID, Set<UUID>> HIGHLIGHTS = new HashMap<>();
    private static final Map<ViewChunk, Integer> VIEW_TICKETS = new HashMap<>();
    private static WallEyeSettings settings;

    private WallEyeManager() {}

    public static void register() {
        WallEyeJournal.register();
        WallEyeParasites.register();
        ServerPlayNetworking.registerGlobalReceiver(WallEyeInteractC2S.ID,
                (packet, context) -> interact(context.player(), packet.eyeId()));
        ServerPlayNetworking.registerGlobalReceiver(WallEyePackets.Ready.ID,
                (packet, context) -> ready(context.player(), packet));
        ServerPlayNetworking.registerGlobalReceiver(WallEyePackets.Place.ID,
                (packet, context) -> place(context.player(), packet));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.getPlayer().getUUID();
            Watch watch = WATCHES.remove(id);
            if (watch != null) releaseTicket(watch);
            PAIRS.remove(id);
            PURSUITS.remove(id);
            NEXT_PLACEMENT.remove(id);
            SENT.remove(id);
            HIGHLIGHTS.remove(id);
        });
        ServerLifecycleEvents.SERVER_STARTING.register(server -> settings = WallEyeSettings.load());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PAIRS.clear();
            PURSUITS.clear();
            NEXT_PLACEMENT.clear();
            WATCHES.clear();
            SENT.clear();
            HIGHLIGHTS.clear();
            VIEW_TICKETS.clear();
        });
    }

    public static boolean inMode(ServerPlayer player) {
        return WallEyeSurface.VIEW_MODE.equals(MonvhuaMod.getClairvoyanceViewMode(player.getUUID()));
    }

    public static void leaveMode(ServerPlayer player) {
        WallEyeJournal.clear(player);
        stopWatch(player);
        UUID id = player.getUUID();
        PAIRS.remove(id);
        PURSUITS.remove(id);
        NEXT_PLACEMENT.remove(id);
        syncHighlights(player, Set.of());
        for (ServerPlayer viewer : player.getServer().getPlayerList().getPlayers()) syncVisible(viewer);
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
        WallEyeParasites.tick(server, now);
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
                pairs.removeIf(pair -> pair.world != owner.level()
                        || (watch == null || watch.pair != pair) && (pair.consumed() || !available(pair, now)));
                boolean enhanced = Evil_Eyes.getRawMonvhuaScore(owner) > 90;
                int interval = enhanced ? settings.generationIntervalTicks() / 2 : settings.generationIntervalTicks();
                int attemptsInterval = Math.max(1, (interval + probeInterval - 1) / probeInterval);
                boolean resonant = enhanced && WallEyeParasites.nearResonantHost(owner);
                if (resonant) attemptsInterval = Math.max(1, attemptsInterval / 2);
                int automaticLimit = enhanced ? settings.maxPairs() * 2 : settings.maxPairs();
                if (!busy(owner) && count(pairs, Kind.AUTOMATIC) < automaticLimit
                        && Math.floorMod(now / probeInterval + id.hashCode(), attemptsInterval) == 0) {
                    Pair pair = generate(owner, now);
                    if (pair != null) pairs.add(pair);
                }
                if (enhanced) {
                    track(owner, pairs, now, detected);
                    WallEyeParasites.detectFromHosts(owner, detected);
                } else {
                    PURSUITS.remove(id);
                }
                WallEyeJournal.scan(owner, journalEyes(owner), settings.detectionRadius(), now, probeInterval);
            } else {
                PAIRS.remove(id);
                PURSUITS.remove(id);
            }
            syncHighlights(owner, detected);
        }
        for (ServerPlayer player : players.getPlayers()) syncVisible(player);
    }

    static List<WallEyeJournal.Eye> journalEyes(ServerPlayer owner) {
        int now = owner.getServer().getTickCount();
        List<WallEyeJournal.Eye> result = new ArrayList<>();
        for (Pair pair : PAIRS.getOrDefault(owner.getUUID(), List.of())) {
            if (pair.world != owner.level() || !available(pair, now)) continue;
            for (Eye eye : pair.kind == Kind.TRAIL ? List.of(pair.first) : List.of(pair.first, pair.second)) {
                if (eye.used) continue;
                Eye other = eye == pair.first ? pair.second : pair.first;
                boolean interactive = pair.kind != Kind.TRAIL && !other.used;
                if (pair.kind == Kind.TRAIL) {
                    interactive = PAIRS.getOrDefault(owner.getUUID(), List.of()).stream()
                            .filter(p -> p.world == owner.level() && p.kind != Kind.TRAIL && available(p, now))
                            .anyMatch(p -> !p.first.used && p.first.surface.equals(other.surface)
                                    || !p.second.used && p.second.surface.equals(other.surface));
                }
                result.add(new WallEyeJournal.Eye(eye.id, eye.surface, pair.kind.ordinal(), pair.expiry,
                        interactive ? other.surface : null));
            }
        }
        return result;
    }

    static void deleteJournalEye(ServerPlayer owner, UUID id) {
        for (Pair pair : PAIRS.getOrDefault(owner.getUUID(), List.of())) {
            if (pair.world != owner.level()) continue;
            if (pair.first.id.equals(id)) pair.first.used = true;
            if (pair.kind != Kind.TRAIL && pair.second.id.equals(id)) pair.second.used = true;
        }
    }

    static boolean eligible(ServerPlayer player) {
        return inMode(player) && player.isAlive() && !player.isSpectator() && !player.getTags().contains("Silenced")
                && Evil_Eyes.hasClairvoyanceItem(player);
    }

    private static boolean available(Pair pair, int now) {
        return now < pair.expiry && valid(pair.world, pair.first.surface) && valid(pair.world, pair.second.surface);
    }

    private static long count(List<Pair> pairs, Kind kind) {
        return pairs.stream().filter(pair -> pair.kind == kind).count();
    }

    private static int expiresAt(int now) {
        return now + settings.pairLifetimeSeconds() * 20;
    }

    private static void place(ServerPlayer owner, WallEyePackets.Place packet) {
        if (!eligible(owner) || busy(owner) || ViewingModeBlocker.isViewing(owner)
                || !ServerPlayNetworking.canSend(owner, WallEyePackets.Visible.ID)) return;
        var held = owner.getMainHandItem();
        if (!held.is(Items.BOOK) && !(held.getItem() instanceof ClairvoyanceItem)) return;

        UUID id = owner.getUUID();
        int now = owner.getServer().getTickCount();
        if (now < NEXT_PLACEMENT.getOrDefault(id, 0)) return;
        HitResult aim = owner.pick(owner.blockInteractionRange(), 1F, false);
        if (!(aim instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !hit.getBlockPos().equals(packet.block()) || hit.getDirection() != packet.face()) return;
        NEXT_PLACEMENT.put(id, now + PLACE_COOLDOWN);

        WallEyeSurface first = new WallEyeSurface(hit.getBlockPos(), hit.getDirection());
        if (!owner.mayInteract(owner.level(), first.block())
                || !valid(owner.level(), first) || !free(owner.level(), first)) {
            owner.displayClientMessage(Component.translatable("message.monvhua.wall_eye.invalid_surface"), true);
            return;
        }
        List<Pair> pairs = PAIRS.computeIfAbsent(id, key -> new ArrayList<>());
        if (pairs.stream().filter(pair -> pair.kind == Kind.MANUAL && pair.world == owner.level()
                && !pair.consumed() && available(pair, now)).count() >= MANUAL_PAIR_LIMIT) {
            owner.displayClientMessage(Component.translatable("message.monvhua.wall_eye.capacity"), true);
            return;
        }
        Pair pair = pairWithRandomEye(owner, first, now, Kind.MANUAL);
        if (pair == null) {
            owner.displayClientMessage(Component.translatable("message.monvhua.wall_eye.no_partner"), true);
            return;
        }
        pairs.add(pair);
        owner.displayClientMessage(Component.translatable("message.monvhua.wall_eye.placed"), true);
    }

    private static Pair generate(ServerPlayer owner, int now) {
        ServerLevel world = owner.level();
        BlockPos origin = owner.blockPosition();
        WallEyeSurface first = sample(world, origin, settings.generationMinDistance(),
                settings.generationMaxDistance(), 12, 80, surface -> free(world, surface));
        return first == null ? null : pairWithRandomEye(owner, first, now, Kind.AUTOMATIC);
    }

    private static Pair pairWithRandomEye(ServerPlayer owner, WallEyeSurface first, int now, Kind kind) {
        ServerLevel world = owner.level();
        WallEyeSurface second = sample(world, first.block(), settings.pairMinDistance(), settings.pairMaxDistance(), 8, 80, surface -> {
            double separation = first.center().distanceToSqr(surface.center());
            double ownerDistance = owner.position().distanceToSqr(surface.center());
            return !first.equals(surface) && free(world, surface) && separation >= squared(settings.pairMinDistance())
                    && separation <= squared(settings.pairMaxDistance()) && ownerDistance <= squared(settings.generationMaxDistance());
        });
        return second == null ? null : new Pair(world, first, second, expiresAt(now), kind);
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
                if (pair.world == world && (pair.first.surface.equals(surface)
                        || pair.kind != Kind.TRAIL && pair.second.surface.equals(surface))) return false;
            }
        }
        return true;
    }

    private static void interact(ServerPlayer player, UUID eyeId) {
        if (!eligible(player) || busy(player) || ViewingModeBlocker.isViewing(player)
                || !ServerPlayNetworking.canSend(player, WallEyePackets.Prepare.ID)) return;
        int now = player.getServer().getTickCount();
        for (Pair pair : PAIRS.getOrDefault(player.getUUID(), List.of())) {
            Eye eye = pair.first.id.equals(eyeId) ? pair.first
                    : pair.kind != Kind.TRAIL && pair.second.id.equals(eyeId) ? pair.second : null;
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

    private static void track(ServerPlayer owner, List<Pair> pairs, int now, Set<UUID> detected) {
        ServerLevel world = owner.level();
        Map<UUID, Pursuit> pursuits = PURSUITS.computeIfAbsent(owner.getUUID(), key -> new HashMap<>());
        for (Pair pair : pairs) {
            if (!available(pair, now)) continue;
            scan(owner, pair.first, pair.second.surface, now, pursuits, detected);
            if (pair.kind != Kind.TRAIL) scan(owner, pair.second, pair.first.surface, now, pursuits, detected);
        }

        long trails = count(pairs, Kind.TRAIL);
        for (var iterator = pursuits.entrySet().iterator(); iterator.hasNext();) {
            var entry = iterator.next();
            Pursuit pursuit = entry.getValue();
            ServerPlayer target = owner.getServer().getPlayerList().getPlayer(entry.getKey());
            if (pursuit.world != world || target == null || target.level() != world || !targetEligible(target)
                    || target.distanceToSqr(owner) > BROADCAST_RANGE_SQ || now - pursuit.lastProgress > PURSUIT_IDLE_LIMIT
                    || !valid(world, pursuit.destination)) {
                iterator.remove();
                continue;
            }
            Vec3 position = target.position();
            double step = pursuit.previous.distanceTo(position);
            pursuit.previous = position;
            // A teleport is a discontinuity, not a traversed section of the trail.
            if (step > TRACK_STEP * 2) {
                iterator.remove();
                continue;
            }
            // A trail eye can take over when the target enters its view after placement.
            pursuit.trail.removeIf(eye -> eye.first.used || !pairs.contains(eye));
            if (detected.contains(target.getUUID()) && pursuit.trail.stream().anyMatch(eye ->
                    available(eye, now) && detects(world, eye.first.surface, target))) {
                pursuit.distance = 0;
                continue;
            }
            pursuit.distance = Math.min(TRACK_STEP, pursuit.distance + step);
            if (trails >= MAX_TRAIL_EYES || pursuit.distance < TRACK_STEP || now < pursuit.nextAttempt) continue;

            pursuit.nextAttempt = now + settings.moveCooldownTicks();
            WallEyeSurface surface = trailSurface(world, target);
            if (surface == null) continue;
            Pair trail = new Pair(world, surface, pursuit.destination, expiresAt(now), Kind.TRAIL);
            pairs.add(trail);
            pursuit.trail.add(trail);
            pursuit.distance = 0;
            trails++;
            pursuit.lastProgress = now;
            if (detects(world, surface, target)) {
                detected.add(target.getUUID());
            }
        }

        if (pursuits.isEmpty()) PURSUITS.remove(owner.getUUID());
    }

    private static WallEyeSurface trailSurface(ServerLevel world, ServerPlayer target) {
        WallEyeSurface fallback = null;
        Vec3 eyes = target.getEyePosition();
        Direction[] faces = Direction.values();
        for (BlockPos block : BlockPos.withinManhattan(target.blockPosition(), 3, 2, 3)) {
            if (!loaded(world, block) || !world.getBlockState(block).isCollisionShapeFullBlock(world, block)) continue;
            for (Direction face : faces) {
                WallEyeSurface surface = new WallEyeSurface(block.immutable(), face);
                if (eyes.subtract(surface.camera()).dot(surface.normal()) <= 0
                        || !valid(world, surface) || !free(world, surface)) continue;
                if (detects(world, surface, target)) return surface;
                if (fallback == null) fallback = surface;
            }
        }
        return fallback;
    }

    private static void scan(ServerPlayer owner, Eye eye, WallEyeSurface destination, int now,
                             Map<UUID, Pursuit> pursuits, Set<UUID> detected) {
        if (eye.used) return;
        ServerLevel world = owner.level();
        Vec3 camera = eye.surface.camera();
        for (ServerPlayer target : world.getEntitiesOfClass(ServerPlayer.class,
                new AABB(camera, camera).inflate(settings.detectionRadius()),
                player -> player != owner && targetEligible(player))) {
            UUID id = target.getUUID();
            if (detected.contains(id) || !detects(world, eye.surface, target)) continue;
            detected.add(id);
            WallEyeParasites.observe(owner, target, now, settings.detectionIntervalTicks());
            Pursuit pursuit = pursuits.get(id);
            if (pursuit == null || pursuit.world != world || !valid(world, pursuit.destination)) {
                if (pursuit == null && pursuits.size() >= MAX_PURSUITS) continue;
                pursuit = new Pursuit(world, destination);
                pursuit.previous = target.position();
                pursuits.put(id, pursuit);
            }
            pursuit.lastProgress = now;
        }
    }

    static boolean targetEligible(ServerPlayer player) {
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

    static boolean loadedBetween(ServerLevel world, Vec3 from, Vec3 to) {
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
        for (var entry : PAIRS.entrySet()) {
            boolean owned = entry.getKey().equals(player.getUUID());
            for (Pair pair : entry.getValue()) {
                if (pair.world != player.level()) continue;
                for (Eye eye : pair.kind == Kind.TRAIL ? List.of(pair.first) : List.of(pair.first, pair.second)) {
                    if (!eye.used && player.distanceToSqr(eye.surface.center()) <= BROADCAST_RANGE_SQ) {
                        next.put(eye.id, new WallEyePackets.Visible(pair.world.dimension().location(), eye.id, eye.surface, owned));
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
                    new WallEyePackets.Visible(entry.getValue().dimension(), entry.getKey(), null, false));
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
        final WallEyeSurface surface;
        boolean used;

        Eye(WallEyeSurface surface) { this.surface = surface; }
    }

    private enum Kind { AUTOMATIC, MANUAL, TRAIL }

    private static final class Pair {
        final ServerLevel world;
        final Eye first;
        final Eye second;
        final int expiry;
        final Kind kind;

        Pair(ServerLevel world, WallEyeSurface first, WallEyeSurface second, int expiry, Kind kind) {
            this.world = world;
            this.first = new Eye(first);
            this.second = new Eye(second);
            this.expiry = expiry;
            this.kind = kind;
        }

        boolean consumed() {
            return first.used && (kind == Kind.TRAIL || second.used);
        }
    }

    private static final class Pursuit {
        final ServerLevel world;
        final WallEyeSurface destination;
        final List<Pair> trail = new ArrayList<>();
        Vec3 previous;
        double distance;
        int lastProgress;
        int nextAttempt;

        Pursuit(ServerLevel world, WallEyeSurface destination) {
            this.world = world;
            this.destination = destination;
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
