package com.kuilunfuzhe.monvhua.features.portal;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.features.portal.network.PortalPackets;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PortalManager {
    public static final int MAX_PORTAL_SIZE = 100;
    private static final double PLANE_EPSILON = 0.08D;
    private static final int COOLDOWN_TICKS = 10;
    private static final int ACTIVATION_DELAY_TICKS = 60;
    private static final int MAX_FLOOD_CELLS = MAX_PORTAL_SIZE * MAX_PORTAL_SIZE;
    private static final double REMOTE_REQUEST_DISTANCE_SQUARED = 256.0D * 256.0D;

    private static final Set<PortalEndpoint> PORTALS = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<UUID, Vec3> LAST_POSITIONS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, Integer> COOLDOWNS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, PortalGroup> GROUPS = new ConcurrentHashMap<>();
    private static final Set<BlockPos> CLEARING_PORTALS = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<RemoteViewKey, RemoteViewSubscription> REMOTE_VIEWS = new ConcurrentHashMap<>();
    private static long nextRemoteGeneration = 1L;
    private static long lastRemoteRequestLogTick = Long.MIN_VALUE / 2L;
    private static long lastRemoteTickLogTick = Long.MIN_VALUE / 2L;
    private static long lastRemoteChunkSendLogTick = Long.MIN_VALUE / 2L;
    private static long lastRemoteChunkSkipLogTick = Long.MIN_VALUE / 2L;
    private static boolean initialized;

    private PortalManager() {
    }

    public static void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        PortalPackets.registerReceivers();
        ServerTickEvents.END_WORLD_TICK.register(PortalManager::tickWorld);
    }

    public static void onPortalPlaced(Level world, BlockPos pos, PortalBlockEntity portal) {
        if (portal.isController()) {
            registerPortal(world, pos);
        }
    }

    public static void onPortalRemoved(Level world, BlockPos pos) {
        unregisterPortal(world, pos);
        removeEndpoint(pos);
        if (!(world instanceof ServerLevel serverWorld)) {
            return;
        }
        PortalGroupStore.get(serverWorld).removeEndpoint(pos);
        ResourceKey<Level> worldKey = serverWorld.dimension();
        for (PortalEndpoint endpoint : new ArrayList<>(PORTALS)) {
            if (!endpoint.worldKey().equals(worldKey)) {
                continue;
            }
            BlockEntity blockEntity = serverWorld.getBlockEntity(endpoint.pos());
            if (blockEntity instanceof PortalBlockEntity portal) {
                PortalLinkData link = portal.getLinkData();
                if (link != null && link.targetPos().equals(pos)) {
                    portal.clearTarget();
                }
            }
        }
    }

    public static void onPortalBlockRemoved(ServerLevel world, BlockPos pos, BlockState removedState) {
        if (CLEARING_PORTALS.contains(pos)) {
            return;
        }
        BlockPos controllerPos = pos;
        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (blockEntity instanceof PortalBlockEntity portal) {
            controllerPos = portal.isController() ? portal.getBlockPos() : portal.getOrigin();
        } else if (!removedState.getValue(PortalBlock.CONTROLLER)) {
            return;
        }
        PortalBlockEntity controller = getController(world, controllerPos);
        if (controller != null) {
            clearPortalSurface(world, controller);
        } else {
            onPortalRemoved(world, controllerPos);
        }
    }

    public static void onFrameRemoved(ServerLevel world, BlockPos framePos) {
        Set<BlockPos> checkedControllers = new HashSet<>();
        for (BlockPos checkPos : BlockPos.betweenClosed(framePos.offset(-1, -1, -1), framePos.offset(1, 1, 1))) {
            BlockEntity blockEntity = world.getBlockEntity(checkPos);
            if (!(blockEntity instanceof PortalBlockEntity portal)) {
                continue;
            }
            BlockPos controllerPos = portal.isController() ? portal.getBlockPos() : portal.getOrigin();
            if (!checkedControllers.add(controllerPos.immutable())) {
                continue;
            }
            PortalBlockEntity controller = getController(world, controllerPos);
            if (controller != null && !isStructureStillValid(world, controller)) {
                clearPortalSurface(world, controller);
            }
        }
    }

    public static boolean tryCreateAt(ServerLevel world, BlockPos framePos, Player player, Direction positiveFacing) {
        Direction facing = positiveFacing == null ? Direction.NORTH : positiveFacing;
        Structure structure = detectStructure(world, facing.getAxis(), framePos);
        if (structure != null) {
            createSurface(world, structure, facing);
            if (player instanceof ServerPlayer serverPlayer) {
                openEditor(world, structure.origin(), serverPlayer);
            }
            return true;
        }
        if (player != null) {
            player.displayClientMessage(Component.literal("Portal frame: no closed rectangular frame found"), true);
        }
        return false;
    }

    public static void openEditor(ServerLevel world, BlockPos controllerPos, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)
                || !(world.getBlockEntity(controllerPos) instanceof PortalBlockEntity portal)
                || !portal.isController()) {
            return;
        }
        loadStoredGroups(world);
        registerExistingEndpoint(world, portal);
        sendEditor(serverPlayer, portal);
    }

    public static void bindToGroup(ServerPlayer player, BlockPos controllerPos, String groupId) {
        if (!(player.level() instanceof ServerLevel world)
                || !canEdit(player, controllerPos)
                || !(world.getBlockEntity(controllerPos) instanceof PortalBlockEntity portal)
                || !portal.isController()) {
            return;
        }
        loadStoredGroups(world);
        registerPortal(world, controllerPos);
        String clean = sanitizeGroup(groupId);
        if (clean.isEmpty()) {
            player.displayClientMessage(Component.literal("Portal group name is empty"), true);
            return;
        }
        removeEndpoint(controllerPos);
        PortalGroupStore.get(world).removeEndpoint(controllerPos);
        PortalGroup group = GROUPS.computeIfAbsent(clean, PortalGroup::new);
        if (!group.add(controllerPos)) {
            player.displayClientMessage(Component.literal("Portal group already has two endpoints"), true);
            sendEditor(player, portal);
            return;
        }
        portal.setGroupId(clean);
        persistGroup(world, group);
        relinkGroup(world, group);
        sendEditor(player, portal);
    }

    public static void deleteGroup(ServerPlayer player, String groupId) {
        String clean = sanitizeGroup(groupId);
        if (clean.isEmpty()) {
            return;
        }
        if (!(player.level() instanceof ServerLevel world)) {
            return;
        }
        loadStoredGroups(world);
        PortalGroup group = GROUPS.remove(clean);
        if (group != null) {
            clearEndpoint(world, group.first);
            clearEndpoint(world, group.second);
        }
        PortalGroupStore.get(world).deleteGroup(clean);
    }

    public static void requestRemoteView(ServerPlayer player, BlockPos sourcePos) {
        requestRemoteView(player, sourcePos, null);
    }

    public static void closeRemoteViewRequest(ServerPlayer player, BlockPos sourcePos) {
        if (player == null || sourcePos == null) {
            return;
        }
        RemoteViewKey remoteViewKey = new RemoteViewKey(player.getUUID(), sourcePos);
        closeRemoteView(player, REMOTE_VIEWS.remove(remoteViewKey));
    }

    public static void requestRemoteView(ServerPlayer player, BlockPos sourcePos, BlockPos requestedViewCenter) {
        RemoteViewKey remoteViewKey = new RemoteViewKey(player.getUUID(), sourcePos);
        if (!(player.level() instanceof ServerLevel world)
                || Vec3.atCenterOf(sourcePos).distanceToSqr(player.getEyePosition()) > REMOTE_REQUEST_DISTANCE_SQUARED) {
            return;
        }
        PortalBlockEntity source = getController(world, sourcePos);
        if (source == null || !source.isActive() || source.getLinkData() == null) {
            closeRemoteView(player, REMOTE_VIEWS.remove(remoteViewKey));
            return;
        }
        PortalBlockEntity target = getController(world, source.getLinkData().targetPos());
        if (target == null || !target.isController()) {
            closeRemoteView(player, REMOTE_VIEWS.remove(remoteViewKey));
            return;
        }
        BlockPos mappedViewCenter = mapRemoteViewCenter(player, source, target);
        BlockPos viewCenter = sanitizeRemoteViewCenter(mappedViewCenter, requestedViewCenter);
        int remoteRadius = PortalViewConfig.clampRemoteRadius(
                world.getServer().getPlayerList().getViewDistance()
        );

        RemoteViewSubscription existing = REMOTE_VIEWS.get(remoteViewKey);
        if (existing != null
                && existing.world == world
                && existing.targetPos.equals(target.getBlockPos())
                && existing.radius == remoteRadius) {
            existing.lastRequestTick = world.getGameTime();
            boolean recentered = existing.recenter(viewCenter);
            logRemoteViewRequest(
                    player,
                    source.getBlockPos(),
                    target.getBlockPos(),
                    mappedViewCenter,
                    requestedViewCenter,
                    viewCenter,
                    existing,
                    recentered ? "refresh_recenter" : "refresh_same_center"
            );
            if (recentered) {
                sendRemoteViewState(player, existing);
            }
            return;
        }
        closeRemoteView(player, REMOTE_VIEWS.remove(remoteViewKey));

        long generation = nextRemoteGeneration++;
        RemoteViewSubscription subscription =
                new RemoteViewSubscription(
                        world,
                        source.getBlockPos(),
                        target.getBlockPos(),
                        viewCenter,
                        remoteRadius,
                        generation,
                        world.getGameTime()
                );
        REMOTE_VIEWS.put(remoteViewKey, subscription);
        logRemoteViewRequest(
                player,
                source.getBlockPos(),
                target.getBlockPos(),
                mappedViewCenter,
                requestedViewCenter,
                viewCenter,
                subscription,
                "new"
        );
        sendRemoteViewState(player, subscription);
        sendRemoteHorizon(player, subscription);
    }

    private static void sendRemoteViewState(ServerPlayer player, RemoteViewSubscription subscription) {
        ServerPlayNetworking.send(player, new PortalPackets.RemoteViewStateS2C(
                true,
                subscription.sourcePos,
                subscription.targetPos,
                subscription.viewCenter,
                subscription.radius,
                subscription.generation
        ));
    }

    public static void markRemoteChunkDirty(ServerLevel world, BlockPos pos) {
        long chunkKey = new ChunkPos(pos).toLong();
        long dueTick = world.getGameTime() + PortalViewConfig.REMOTE_DIRTY_DELAY_TICKS;
        for (RemoteViewSubscription subscription : REMOTE_VIEWS.values()) {
            if (subscription.world == world && subscription.contains(chunkKey)) {
                subscription.dirtyChunks.merge(chunkKey, dueTick, Math::min);
            }
        }
    }

    private static void sendEditor(ServerPlayer player, PortalBlockEntity portal) {
        List<String> names = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        List<PortalGroup> groups = new ArrayList<>(GROUPS.values());
        groups.sort(Comparator.comparing(group -> group.id));
        for (PortalGroup group : groups) {
            names.add(group.id);
            counts.add(group.count());
        }
        ServerPlayNetworking.send(player, new PortalPackets.OpenEditorS2C(
                portal.getBlockPos(),
                portal.getGroupId(),
                names.toArray(String[]::new),
                counts.stream().mapToInt(Integer::intValue).toArray()
        ));
    }

    private static boolean canEdit(ServerPlayer player, BlockPos pos) {
        return Vec3.atCenterOf(pos).distanceToSqr(player.getEyePosition()) <= 64.0D;
    }

    private static void registerExistingEndpoint(ServerLevel world, PortalBlockEntity portal) {
        registerPortal(world, portal.getBlockPos());
        if (!portal.getGroupId().isEmpty()) {
            PortalGroup group = GROUPS.computeIfAbsent(portal.getGroupId(), PortalGroup::new);
            if (group.add(portal.getBlockPos())) {
                persistGroup(world, group);
            }
        }
    }

    private static void loadStoredGroups(ServerLevel world) {
        PortalGroupStore store = PortalGroupStore.get(world);
        for (String name : store.names()) {
            String clean = sanitizeGroup(name);
            if (clean.isEmpty()) {
                continue;
            }
            PortalGroup group = GROUPS.computeIfAbsent(clean, PortalGroup::new);
            for (BlockPos endpoint : store.endpoints(clean)) {
                group.add(endpoint);
            }
        }
    }

    private static void persistGroup(ServerLevel world, PortalGroup group) {
        if (group != null) {
            PortalGroupStore.get(world).setEndpoints(group.id, group.positions());
        }
    }

    private static void removeEndpoint(BlockPos pos) {
        for (PortalGroup group : GROUPS.values()) {
            group.remove(pos);
        }
    }

    private static void clearEndpoint(Level world, BlockPos pos) {
        if (pos == null) {
            return;
        }
        PortalBlockEntity portal = world instanceof ServerLevel serverWorld
                ? getController(serverWorld, pos)
                : world.getBlockEntity(pos) instanceof PortalBlockEntity found ? found : null;
        if (portal != null) {
            portal.setGroupId("");
            portal.clearTarget();
        }
    }

    private static void relinkGroup(ServerLevel world, PortalGroup group) {
        PortalBlockEntity first = group.first == null ? null : getController(world, group.first);
        PortalBlockEntity second = group.second == null ? null : getController(world, group.second);
        if (first == null || second == null) {
            if (first != null) {
                first.clearTarget();
            }
            if (second != null) {
                second.clearTarget();
            }
            return;
        }
        registerPortal(world, first.getBlockPos());
        registerPortal(world, second.getBlockPos());
        long activeTick = world.getGameTime() + ACTIVATION_DELAY_TICKS;
        first.setTarget(second.getBlockPos(), second.getFacing(), second.getPortalCenter(), activeTick);
        second.setTarget(first.getBlockPos(), first.getFacing(), first.getPortalCenter(), activeTick);
    }

    private static PortalBlockEntity getController(ServerLevel world, BlockPos pos) {
        if (pos == null) {
            return null;
        }
        world.getChunk(pos);
        return world.getBlockEntity(pos) instanceof PortalBlockEntity portal && portal.isController() ? portal : null;
    }

    private static String sanitizeGroup(String groupId) {
        if (groupId == null) {
            return "";
        }
        String trimmed = groupId.trim();
        if (trimmed.length() > 32) {
            trimmed = trimmed.substring(0, 32);
        }
        return trimmed;
    }

    private static Structure detectStructure(ServerLevel world, Direction.Axis axis, BlockPos framePos) {
        int fixed = fixed(axis, framePos);
        int h = horizontal(axis, framePos);
        int y = vertical(axis, framePos);
        int[][] adjacent = {{h + 1, y}, {h - 1, y}, {h, y + 1}, {h, y - 1}};
        for (int[] seed : adjacent) {
            Structure structure = floodInterior(world, axis, fixed, seed[0], seed[1]);
            if (structure != null) {
                return structure;
            }
        }
        return null;
    }

    private static Structure floodInterior(ServerLevel world, Direction.Axis axis, int fixed, int seedH, int seedY) {
        BlockPos seedPos = pos(axis, fixed, seedH, seedY);
        if (!isInterior(world.getBlockState(seedPos))) {
            return null;
        }
        ArrayDeque<Cell> queue = new ArrayDeque<>();
        Set<Cell> visited = ConcurrentHashMap.newKeySet();
        Cell seed = new Cell(seedH, seedY);
        queue.add(seed);
        visited.add(seed);
        int minH = seedH;
        int maxH = seedH;
        int minY = seedY;
        int maxY = seedY;
        while (!queue.isEmpty()) {
            Cell cell = queue.removeFirst();
            minH = Math.min(minH, cell.h);
            maxH = Math.max(maxH, cell.h);
            minY = Math.min(minY, cell.y);
            maxY = Math.max(maxY, cell.y);
            if (maxH - minH + 1 > MAX_PORTAL_SIZE || maxY - minY + 1 > MAX_PORTAL_SIZE || visited.size() > MAX_FLOOD_CELLS) {
                return null;
            }
            addInteriorNeighbor(world, axis, fixed, cell.h + 1, cell.y, visited, queue);
            addInteriorNeighbor(world, axis, fixed, cell.h - 1, cell.y, visited, queue);
            addInteriorNeighbor(world, axis, fixed, cell.h, cell.y + 1, visited, queue);
            addInteriorNeighbor(world, axis, fixed, cell.h, cell.y - 1, visited, queue);
        }
        int width = maxH - minH + 1;
        int height = maxY - minY + 1;
        if (width < 1 || height < 1 || width > MAX_PORTAL_SIZE || height > MAX_PORTAL_SIZE) {
            return null;
        }
        for (int yy = minY; yy <= maxY; yy++) {
            for (int hh = minH; hh <= maxH; hh++) {
                if (!isInterior(world.getBlockState(pos(axis, fixed, hh, yy)))) {
                    return null;
                }
            }
        }
        for (int hh = minH - 1; hh <= maxH + 1; hh++) {
            if (!isFrame(world.getBlockState(pos(axis, fixed, hh, minY - 1)))
                    || !isFrame(world.getBlockState(pos(axis, fixed, hh, maxY + 1)))) {
                return null;
            }
        }
        for (int yy = minY; yy <= maxY; yy++) {
            if (!isFrame(world.getBlockState(pos(axis, fixed, minH - 1, yy)))
                    || !isFrame(world.getBlockState(pos(axis, fixed, maxH + 1, yy)))) {
                return null;
            }
        }
        return new Structure(axis, fixed, minH, minY, width, height, pos(axis, fixed, minH, minY));
    }

    private static void addInteriorNeighbor(ServerLevel world, Direction.Axis axis, int fixed, int h, int y,
                                            Set<Cell> visited, ArrayDeque<Cell> queue) {
        Cell cell = new Cell(h, y);
        if (!visited.contains(cell) && isInterior(world.getBlockState(pos(axis, fixed, h, y)))) {
            visited.add(cell);
            queue.addLast(cell);
        }
    }

    private static boolean isFrame(BlockState state) {
        return state.is(PortalItems.FRAME_BLOCK);
    }

    private static boolean isInterior(BlockState state) {
        return state.isAir()
                || state.canBeReplaced()
                || state.is(Blocks.FIRE)
                || state.is(PortalItems.PORTAL_BLOCK);
    }

    private static void createSurface(ServerLevel world, Structure structure, Direction facing) {
        BlockPos origin = structure.origin();
        for (int y = 0; y < structure.height(); y++) {
            for (int h = 0; h < structure.width(); h++) {
                BlockPos pos = pos(structure.axis(), structure.fixed(), structure.minH() + h, structure.minY() + y);
                boolean controller = pos.equals(origin);
                BlockState state = PortalItems.PORTAL_BLOCK.defaultBlockState()
                        .setValue(PortalBlock.FACING, facing)
                        .setValue(PortalBlock.CONTROLLER, controller);
                world.setBlock(pos, state, Block.UPDATE_ALL);
                if (world.getBlockEntity(pos) instanceof PortalBlockEntity portal) {
                    portal.setStructure(origin, structure.width(), structure.height());
                    if (controller) {
                        registerPortal(world, pos);
                    }
                }
            }
        }
    }

    private static int fixed(Direction.Axis axis, BlockPos pos) {
        return switch (axis) {
            case X -> pos.getX();
            case Y -> pos.getY();
            case Z -> pos.getZ();
        };
    }

    private static int horizontal(Direction.Axis axis, BlockPos pos) {
        return axis == Direction.Axis.X ? pos.getZ() : pos.getX();
    }

    private static int vertical(Direction.Axis axis, BlockPos pos) {
        return axis == Direction.Axis.Y ? pos.getZ() : pos.getY();
    }

    private static BlockPos pos(Direction.Axis axis, int fixed, int h, int y) {
        return switch (axis) {
            case X -> new BlockPos(fixed, y, h);
            case Y -> new BlockPos(h, fixed, y);
            case Z -> new BlockPos(h, y, fixed);
        };
    }

    private static void tickWorld(ServerLevel world) {
        pruneCooldowns();
        tickPortalActivation(world);
        tickRemoteViews(world);
        for (ServerPlayer player : world.players()) {
            UUID playerId = player.getUUID();
            Vec3 currentPos = player.position();
            Vec3 previousPos = LAST_POSITIONS.put(playerId, currentPos);
            if (previousPos == null) {
                continue;
            }
            int cooldown = COOLDOWNS.getOrDefault(playerId, 0);
            if (cooldown > 0) {
                COOLDOWNS.put(playerId, cooldown - 1);
                continue;
            }
            PortalBlockEntity portal = findNearbyPortal(world, currentPos);
            if (portal == null || !portal.isActive()) {
                continue;
            }
            PortalLinkData link = portal.getLinkData();
            if (link == null) {
                continue;
            }
            if (crossedPortalPlane(portal, previousPos, currentPos)) {
                teleportPlayer(world, player, portal, link);
                COOLDOWNS.put(playerId, COOLDOWN_TICKS);
                LAST_POSITIONS.put(playerId, player.position());
            }
        }
    }

    private static void tickRemoteViews(ServerLevel world) {
        Iterator<Map.Entry<RemoteViewKey, RemoteViewSubscription>> iterator = REMOTE_VIEWS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<RemoteViewKey, RemoteViewSubscription> entry = iterator.next();
            RemoteViewSubscription subscription = entry.getValue();
            if (subscription.world != world) {
                continue;
            }
            ServerPlayer player = world.getServer().getPlayerList().getPlayer(entry.getKey().playerId());
            if (player == null
                    || player.level() != world
                    || world.getGameTime() - subscription.lastRequestTick > PortalViewConfig.REMOTE_VIEW_TIMEOUT_TICKS) {
                iterator.remove();
                closeRemoteView(player, subscription);
                continue;
            }

            int initialBefore = subscription.pendingChunks.size();
            int initialSent = 0;
            int initialBudget = PortalViewConfig.REMOTE_INITIAL_CHUNKS_PER_TICK;
            while (initialBudget-- > 0 && !subscription.pendingChunks.isEmpty()) {
                sendRemoteChunk(player, subscription, subscription.pendingChunks.removeFirst());
                initialSent++;
            }

            int dirtyBefore = subscription.dirtyChunks.size();
            int dirtySent = 0;
            int dirtyBudget = PortalViewConfig.REMOTE_DIRTY_CHUNKS_PER_TICK;
            Iterator<Map.Entry<Long, Long>> dirtyIterator = subscription.dirtyChunks.entrySet().iterator();
            while (dirtyBudget > 0 && dirtyIterator.hasNext()) {
                Map.Entry<Long, Long> dirty = dirtyIterator.next();
                if (dirty.getValue() > world.getGameTime()) {
                    continue;
                }
                dirtyIterator.remove();
                sendRemoteChunk(player, subscription, new ChunkPos(dirty.getKey()));
                dirtyBudget--;
                dirtySent++;
            }

            logRemoteViewTick(player, subscription, initialBefore, initialSent, dirtyBefore, dirtySent);

            if (world.getGameTime() - subscription.lastTicketRefreshTick >= 100L) {
                subscription.lastTicketRefreshTick = world.getGameTime();
                for (long ticketed : subscription.ticketedChunks) {
                    world.getChunkSource().addTicketWithRadius(
                            TicketType.PORTAL,
                            new ChunkPos(ticketed),
                            PortalViewConfig.REMOTE_VIEW_TICKET_RADIUS
                    );
                }
            }

            if (world.getGameTime() - subscription.lastHorizonTick >= PortalViewConfig.PORTAL_HORIZON_UPDATE_INTERVAL_TICKS) {
                sendRemoteHorizon(player, subscription);
            }
        }
    }

    private static void sendRemoteHorizon(ServerPlayer player, RemoteViewSubscription subscription) {
        if (player == null || player.connection == null || subscription == null) {
            return;
        }

        int gridRadius = PortalViewConfig.PORTAL_HORIZON_GRID_RADIUS;
        int side = gridRadius * 2 + 1;
        int sampleCount = Math.min(side * side, PortalViewConfig.PORTAL_HORIZON_MAX_SAMPLES);
        int[] heights = new int[sampleCount];
        int[] colors = new int[sampleCount];
        int step = Math.max(1, PortalViewConfig.PORTAL_HORIZON_STEP_BLOCKS);
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        int index = 0;

        for (int dz = -gridRadius; dz <= gridRadius && index < sampleCount; dz++) {
            for (int dx = -gridRadius; dx <= gridRadius && index < sampleCount; dx++) {
                int x = subscription.viewCenter.getX() + dx * step;
                int z = subscription.viewCenter.getZ() + dz * step;
                int topY = sampleTopY(subscription.world, x, z);
                heights[index] = topY;
                colors[index] = terrainColor(topY, subscription.world.getSeaLevel());
                minY = Math.min(minY, topY);
                maxY = Math.max(maxY, topY);
                index++;
            }
        }

        if (minY == Integer.MAX_VALUE) {
            minY = subscription.world.getMinY();
            maxY = subscription.world.getSeaLevel();
        }

        subscription.lastHorizonTick = subscription.world.getGameTime();
        ServerPlayNetworking.send(player, new PortalPackets.RemoteHorizonS2C(
                subscription.sourcePos,
                subscription.generation,
                subscription.viewCenter,
                step,
                gridRadius,
                minY,
                maxY,
                0xFF78A7FF,
                0xFFC8D8EA,
                heights,
                colors
        ));
    }

    private static int sampleTopY(ServerLevel world, int x, int z) {
        try {
            return world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        } catch (RuntimeException ignored) {
            return world.getSeaLevel();
        }
    }

    private static int terrainColor(int y, int seaLevel) {
        if (y <= seaLevel - 2) {
            return 0xFF2E6EA8;
        }
        if (y <= seaLevel + 1) {
            return 0xFF8AA05D;
        }
        if (y >= 120) {
            return 0xFFE7E7DF;
        }
        if (y >= 92) {
            return 0xFF8A8468;
        }
        return 0xFF5F8F4E;
    }

    private static void sendRemoteChunk(ServerPlayer player, RemoteViewSubscription subscription, ChunkPos pos) {
        if (player == null || player.connection == null) {
            return;
        }
        if (!subscription.contains(pos.toLong())) {
            logRemoteChunkSkipped(player, subscription, pos, "outside_subscription_accept_set");
            return;
        }
        subscription.world.getChunkSource().addTicketWithRadius(
                TicketType.PORTAL,
                pos,
                PortalViewConfig.REMOTE_VIEW_TICKET_RADIUS
        );
        subscription.ticketedChunks.add(pos.toLong());
        LevelChunk chunk = subscription.world.getChunk(pos.x, pos.z);
        ServerPlayNetworking.send(player, new PortalPackets.RemoteChunkS2C(
                subscription.sourcePos,
                subscription.generation,
                chunk
        ));
        logRemoteChunkSent(player, subscription, pos, chunk);
    }

    private static void closeRemoteView(ServerPlayer player, RemoteViewSubscription subscription) {
        if (subscription == null) {
            return;
        }
        MonvhuaMod.LOGGER.info(
                "[Monvhua] Portal remote view closed: player={} gen={} target={} targetChunk={} center={} centerChunk={} radius={} accepted={} pending={} dirty={} ticketed={}",
                playerName(player),
                subscription.generation,
                subscription.targetPos,
                chunkString(subscription.targetPos),
                subscription.viewCenter,
                chunkString(subscription.viewCenter),
                subscription.radius,
                subscription.acceptedChunks.size(),
                subscription.pendingChunks.size(),
                subscription.dirtyChunks.size(),
                subscription.ticketedChunks.size()
        );
        for (long ticketed : subscription.ticketedChunks) {
            subscription.world.getChunkSource().removeTicketWithRadius(
                    TicketType.PORTAL,
                    new ChunkPos(ticketed),
                    PortalViewConfig.REMOTE_VIEW_TICKET_RADIUS
            );
        }
        if (player != null && player.connection != null) {
            ServerPlayNetworking.send(player, new PortalPackets.RemoteViewStateS2C(
                    false,
                    subscription.sourcePos,
                    BlockPos.ZERO,
                    BlockPos.ZERO,
                    0,
                    subscription.generation
            ));
        }
    }

    private static void logRemoteViewRequest(ServerPlayer player, BlockPos sourcePos, BlockPos targetPos,
                                             BlockPos mappedViewCenter, BlockPos requestedViewCenter,
                                             BlockPos sanitizedViewCenter, RemoteViewSubscription subscription,
                                             String action) {
        long tick = subscription.world.getGameTime();
        boolean important = "new".equals(action) || "refresh_recenter".equals(action);
        if (!important && !shouldRemoteServerLog(tick, lastRemoteRequestLogTick)) {
            return;
        }
        lastRemoteRequestLogTick = tick;
        MonvhuaMod.LOGGER.info(
                "[Monvhua] Portal remote request {}: player={} tick={} gen={} source={} sourceChunk={} target={} targetChunk={} mappedCenter={} mappedChunk={} requestedCenter={} requestedChunk={} viewCenter={} centerChunk={} radius={} accepted={} pending={} dirty={} ticketed={}",
                action,
                playerName(player),
                tick,
                subscription.generation,
                sourcePos,
                chunkString(sourcePos),
                targetPos,
                chunkString(targetPos),
                mappedViewCenter,
                chunkString(mappedViewCenter),
                requestedViewCenter,
                chunkString(requestedViewCenter),
                sanitizedViewCenter,
                chunkString(sanitizedViewCenter),
                subscription.radius,
                subscription.acceptedChunks.size(),
                subscription.pendingChunks.size(),
                subscription.dirtyChunks.size(),
                subscription.ticketedChunks.size()
        );
    }

    private static void logRemoteViewTick(ServerPlayer player, RemoteViewSubscription subscription,
                                          int initialBefore, int initialSent,
                                          int dirtyBefore, int dirtySent) {
        long tick = subscription.world.getGameTime();
        if (!shouldRemoteServerLog(tick, lastRemoteTickLogTick)) {
            return;
        }
        lastRemoteTickLogTick = tick;
        MonvhuaMod.LOGGER.info(
                "[Monvhua] Portal remote tick: player={} tick={} gen={} targetChunk={} centerChunk={} radius={} initialSent={}/{} dirtySent={}/{} pendingAfter={} dirtyAfter={} ticketed={}",
                playerName(player),
                tick,
                subscription.generation,
                chunkString(subscription.targetPos),
                chunkString(subscription.viewCenter),
                subscription.radius,
                initialSent,
                initialBefore,
                dirtySent,
                dirtyBefore,
                subscription.pendingChunks.size(),
                subscription.dirtyChunks.size(),
                subscription.ticketedChunks.size()
        );
    }

    private static void logRemoteChunkSent(ServerPlayer player, RemoteViewSubscription subscription,
                                           ChunkPos pos, LevelChunk chunk) {
        long tick = subscription.world.getGameTime();
        boolean probeChunk = isProbeRemoteChunk(subscription, pos);
        if (!probeChunk && !shouldRemoteServerLog(tick, lastRemoteChunkSendLogTick)) {
            return;
        }
        if (!probeChunk) {
            lastRemoteChunkSendLogTick = tick;
        }
        MonvhuaMod.LOGGER.info(
                "[Monvhua] Portal remote chunk sent: player={} tick={} gen={} chunk={} probe={} targetChunk={} centerChunk={} radius={} accepted={} pending={} dirty={} ticketed={} sections={}",
                playerName(player),
                tick,
                subscription.generation,
                chunkString(pos),
                probeChunk,
                chunkString(subscription.targetPos),
                chunkString(subscription.viewCenter),
                subscription.radius,
                subscription.acceptedChunks.size(),
                subscription.pendingChunks.size(),
                subscription.dirtyChunks.size(),
                subscription.ticketedChunks.size(),
                chunk.getSections().length
        );
    }

    private static void logRemoteChunkSkipped(ServerPlayer player, RemoteViewSubscription subscription,
                                              ChunkPos pos, String reason) {
        long tick = subscription.world.getGameTime();
        if (!shouldRemoteServerLog(tick, lastRemoteChunkSkipLogTick)) {
            return;
        }
        lastRemoteChunkSkipLogTick = tick;
        MonvhuaMod.LOGGER.info(
                "[Monvhua] Portal remote chunk skipped: player={} tick={} gen={} chunk={} reason={} targetChunk={} centerChunk={} radius={} accepted={} pending={} dirty={} ticketed={}",
                playerName(player),
                tick,
                subscription.generation,
                chunkString(pos),
                reason,
                chunkString(subscription.targetPos),
                chunkString(subscription.viewCenter),
                subscription.radius,
                subscription.acceptedChunks.size(),
                subscription.pendingChunks.size(),
                subscription.dirtyChunks.size(),
                subscription.ticketedChunks.size()
        );
    }

    private static boolean isProbeRemoteChunk(RemoteViewSubscription subscription, ChunkPos pos) {
        ChunkPos targetChunk = new ChunkPos(subscription.targetPos);
        if (targetChunk.equals(pos)) {
            return true;
        }
        ChunkPos centerChunk = new ChunkPos(subscription.viewCenter);
        int radius = Math.max(0, PortalViewConfig.REMOTE_PUBLISH_CORE_RADIUS_CHUNKS);
        return Math.max(Math.abs(pos.x - centerChunk.x), Math.abs(pos.z - centerChunk.z)) <= radius;
    }

    private static boolean shouldRemoteServerLog(long tick, long lastTick) {
        return lastTick == Long.MIN_VALUE / 2L
                || tick - lastTick >= PortalViewConfig.PORTAL_FREEZE_LOG_INTERVAL_TICKS
                || tick < lastTick;
    }

    private static String playerName(ServerPlayer player) {
        return player == null ? "null" : player.getName().getString();
    }

    private static String chunkString(BlockPos pos) {
        if (pos == null) {
            return "null";
        }
        ChunkPos chunk = new ChunkPos(pos);
        return chunk.x + "," + chunk.z;
    }

    private static String chunkString(ChunkPos pos) {
        return pos == null ? "null" : pos.x + "," + pos.z;
    }

    private static void tickPortalActivation(ServerLevel world) {
        ResourceKey<Level> worldKey = world.dimension();
        for (PortalEndpoint endpoint : new ArrayList<>(PORTALS)) {
            if (!endpoint.worldKey().equals(worldKey)) {
                continue;
            }
            if (world.getBlockEntity(endpoint.pos()) instanceof PortalBlockEntity portal) {
                portal.tickActivation(world);
            }
        }
    }

    private static void pruneCooldowns() {
        Iterator<UUID> iterator = COOLDOWNS.keySet().iterator();
        while (iterator.hasNext()) {
            UUID id = iterator.next();
            if (COOLDOWNS.getOrDefault(id, 0) <= 0) {
                iterator.remove();
            }
        }
    }

    private static PortalBlockEntity findNearbyPortal(ServerLevel world, Vec3 pos) {
        BlockPos base = BlockPos.containing(pos);
        for (BlockPos checkPos : BlockPos.betweenClosed(base.offset(-2, -2, -2), base.offset(2, 3, 2))) {
            BlockEntity blockEntity = world.getBlockEntity(checkPos);
            if (blockEntity instanceof PortalBlockEntity portal) {
                BlockPos controllerPos = portal.isController() ? portal.getBlockPos() : portal.getOrigin();
                if (world.getBlockEntity(controllerPos) instanceof PortalBlockEntity controller
                        && controller.isController()
                        && isInsidePortalRect(controller, pos)) {
                    registerPortal(world, controllerPos);
                    return controller;
                }
            }
        }
        return null;
    }

    private static boolean crossedPortalPlane(PortalBlockEntity portal, Vec3 previousPos, Vec3 currentPos) {
        PortalFrame frame = portal.getFrame();
        double previousSide = previousPos.subtract(frame.center()).dot(frame.normal());
        double currentSide = currentPos.subtract(frame.center()).dot(frame.normal());
        return previousSide > PLANE_EPSILON && currentSide <= PLANE_EPSILON;
    }

    private static boolean isInsidePortalRect(PortalBlockEntity portal, Vec3 pos) {
        return portal.getFrame().containsProjection(pos, 0.1D);
    }

    private static void teleportPlayer(ServerLevel world, ServerPlayer player, PortalBlockEntity portal, PortalLinkData link) {
        PortalBlockEntity targetPortal = getController(world, link.targetPos());
        if (targetPortal == null) {
            portal.clearTarget();
            return;
        }
        PortalFrame sourceFrame = portal.getFrame();
        PortalFrame targetFrame = targetPortal.getFrame();
        Vec3 targetPos = PortalTransform.mapPointToExitSide(
                player.position(),
                sourceFrame,
                targetFrame,
                PortalViewConfig.TELEPORT_EXIT_OFFSET
        );
        Vec3 mappedVelocity = PortalTransform.mapVector(player.getDeltaMovement(), sourceFrame, targetFrame);
        PortalTransform.Rotation rotation = PortalTransform.mapRotation(
                player.getYRot(),
                player.getXRot(),
                sourceFrame,
                targetFrame
        );

        player.teleportTo(world, targetPos.x, targetPos.y, targetPos.z,
                java.util.Set.of(), rotation.yaw(), rotation.pitch(), false);
        player.setDeltaMovement(mappedVelocity);
        player.hurtMarked = true;
    }

    private static boolean isStructureStillValid(ServerLevel world, PortalBlockEntity portal) {
        BlockPos origin = portal.getOrigin();
        Direction.Axis axis = portal.getFacing().getAxis();
        int fixed = fixed(axis, origin);
        int minH = horizontal(axis, origin);
        int minY = vertical(axis, origin);
        int width = portal.getPortalWidth();
        int height = portal.getPortalHeight();
        for (int y = 0; y < height; y++) {
            for (int h = 0; h < width; h++) {
                if (!world.getBlockState(pos(axis, fixed, minH + h, minY + y)).is(PortalItems.PORTAL_BLOCK)) {
                    return false;
                }
            }
        }
        for (int h = minH - 1; h <= minH + width; h++) {
            if (!isFrame(world.getBlockState(pos(axis, fixed, h, minY - 1)))
                    || !isFrame(world.getBlockState(pos(axis, fixed, h, minY + height)))) {
                return false;
            }
        }
        for (int y = minY; y < minY + height; y++) {
            if (!isFrame(world.getBlockState(pos(axis, fixed, minH - 1, y)))
                    || !isFrame(world.getBlockState(pos(axis, fixed, minH + width, y)))) {
                return false;
            }
        }
        return true;
    }

    private static void clearPortalSurface(ServerLevel world, PortalBlockEntity controller) {
        BlockPos origin = controller.getOrigin();
        Direction.Axis axis = controller.getFacing().getAxis();
        int fixed = fixed(axis, origin);
        int minH = horizontal(axis, origin);
        int minY = vertical(axis, origin);
        int width = controller.getPortalWidth();
        int height = controller.getPortalHeight();
        onPortalRemoved(world, controller.getBlockPos());
        for (int y = 0; y < height; y++) {
            for (int h = 0; h < width; h++) {
                BlockPos surfacePos = pos(axis, fixed, minH + h, minY + y);
                if (!world.getBlockState(surfacePos).is(PortalItems.PORTAL_BLOCK)) {
                    continue;
                }
                BlockPos immutable = surfacePos.immutable();
                CLEARING_PORTALS.add(immutable);
                world.setBlock(surfacePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                CLEARING_PORTALS.remove(immutable);
            }
        }
    }

    private static void registerPortal(Level world, BlockPos pos) {
        PORTALS.add(new PortalEndpoint(world.dimension(), pos));
    }

    private static void unregisterPortal(Level world, BlockPos pos) {
        PORTALS.remove(new PortalEndpoint(world.dimension(), pos));
    }

    private record PortalEndpoint(ResourceKey<Level> worldKey, BlockPos pos) {
        private PortalEndpoint {
            pos = pos.immutable();
        }
    }

    private static BlockPos mapRemoteViewCenter(ServerPlayer player,
                                                PortalBlockEntity source,
        PortalBlockEntity target) {
        PortalFrame sourceFrame = source.getFrame();
        PortalFrame targetFrame = target.getFrame();
        PortalViewTransform.View view = PortalViewTransform.compute(
                player.getEyePosition(),
                player.getViewVector(1.0F),
                new Vec3(0.0D, 1.0D, 0.0D),
                sourceFrame,
                targetFrame,
                PortalViewConfig.PORTAL_VIEW_MIN_EXIT_OFFSET,
                PortalViewConfig.REMOTE_VIEW_CENTER_LEAD_BLOCKS
        );
        if (view != null) {
            return view.remoteViewCenter();
        }
        Vec3 mapped = PortalTransform.mapPointForView(
                player.getEyePosition(),
                sourceFrame,
                targetFrame,
                PortalViewConfig.PORTAL_VIEW_MIN_EXIT_OFFSET
        );
        return BlockPos.containing(mapped.x, mapped.y, mapped.z);
    }

    private static BlockPos sanitizeRemoteViewCenter(BlockPos mappedViewCenter, BlockPos requestedViewCenter) {
        if (requestedViewCenter == null) {
            return mappedViewCenter;
        }
        double maxDistance = PortalViewConfig.MAX_REMOTE_VIEW_RADIUS * 32.0D;
        double dx = requestedViewCenter.getX() - mappedViewCenter.getX();
        double dz = requestedViewCenter.getZ() - mappedViewCenter.getZ();
        if (dx * dx + dz * dz > maxDistance * maxDistance) {
            return mappedViewCenter;
        }
        return requestedViewCenter.immutable();
    }

    private static Vec3 normal(Direction direction) {
        return new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }

    private record Cell(int h, int y) {
    }

    private record Structure(Direction.Axis axis, int fixed, int minH, int minY, int width, int height, BlockPos origin) {
    }

    private static final class PortalGroup {
        private final String id;
        private BlockPos first;
        private BlockPos second;

        private PortalGroup(String id) {
            this.id = id;
        }

        private boolean add(BlockPos pos) {
            BlockPos immutable = pos.immutable();
            if (immutable.equals(first) || immutable.equals(second)) {
                return true;
            }
            if (first == null) {
                first = immutable;
                return true;
            }
            if (second == null) {
                second = immutable;
                return true;
            }
            return false;
        }

        private void remove(BlockPos pos) {
            if (pos == null) {
                return;
            }
            if (pos.equals(first)) {
                first = null;
            }
            if (pos.equals(second)) {
                second = null;
            }
        }

        private int count() {
            return (first == null ? 0 : 1) + (second == null ? 0 : 1);
        }

        private List<BlockPos> positions() {
            List<BlockPos> positions = new ArrayList<>(2);
            if (first != null) {
                positions.add(first);
            }
            if (second != null) {
                positions.add(second);
            }
            return positions;
        }
    }

    private static final class RemoteViewSubscription {
        private final ServerLevel world;
        private final BlockPos sourcePos;
        private final BlockPos targetPos;
        private final int radius;
        private final long generation;
        private final ArrayDeque<ChunkPos> pendingChunks;
        private final Set<Long> acceptedChunks = new HashSet<>();
        private final Set<Long> ticketedChunks = new HashSet<>();
        private final Map<Long, Long> dirtyChunks = new HashMap<>();
        private BlockPos viewCenter;
        private long lastRequestTick;
        private long lastTicketRefreshTick;
        private long lastHorizonTick;

        private RemoteViewSubscription(ServerLevel world, BlockPos sourcePos, BlockPos targetPos, BlockPos viewCenter,
                                       int radius, long generation, long currentTick) {
            this.world = world;
            this.sourcePos = sourcePos.immutable();
            this.targetPos = targetPos.immutable();
            this.viewCenter = viewCenter.immutable();
            this.radius = radius;
            this.generation = generation;
            this.lastRequestTick = currentTick;
            this.lastTicketRefreshTick = currentTick;
            this.lastHorizonTick = Long.MIN_VALUE / 2L;

            List<ChunkPos> ordered = buildOrderedChunks(this.targetPos, this.viewCenter, radius);
            for (ChunkPos pos : ordered) {
                acceptedChunks.add(pos.toLong());
            }
            this.pendingChunks = new ArrayDeque<>(ordered);
        }

        private boolean contains(long chunkKey) {
            return acceptedChunks.contains(chunkKey);
        }

        private boolean recenter(BlockPos newViewCenter) {
            ChunkPos previousCenter = new ChunkPos(viewCenter);
            ChunkPos nextCenter = new ChunkPos(newViewCenter);
            if (previousCenter.equals(nextCenter)) {
                return false;
            }
            int chunkDistance = Math.max(
                    Math.abs(previousCenter.x - nextCenter.x),
                    Math.abs(previousCenter.z - nextCenter.z)
            );
            if (chunkDistance < PortalViewConfig.REMOTE_VIEW_RECENTER_HYSTERESIS_CHUNKS) {
                return false;
            }

            List<ChunkPos> ordered = buildOrderedChunks(targetPos, newViewCenter, radius);
            Set<Long> nextAccepted = new HashSet<>();
            for (ChunkPos pos : ordered) {
                nextAccepted.add(pos.toLong());
            }

            pendingChunks.removeIf(pos -> !nextAccepted.contains(pos.toLong()));
            dirtyChunks.keySet().removeIf(chunkKey -> !nextAccepted.contains(chunkKey));

            Iterator<Long> ticketIterator = ticketedChunks.iterator();
            while (ticketIterator.hasNext()) {
                long chunkKey = ticketIterator.next();
                if (nextAccepted.contains(chunkKey)) {
                    continue;
                }
                world.getChunkSource().removeTicketWithRadius(
                        TicketType.PORTAL,
                        new ChunkPos(chunkKey),
                        PortalViewConfig.REMOTE_VIEW_TICKET_RADIUS
                );
                ticketIterator.remove();
            }

            for (ChunkPos pos : ordered) {
                if (!acceptedChunks.contains(pos.toLong())) {
                    pendingChunks.addLast(pos);
                }
            }
            acceptedChunks.clear();
            acceptedChunks.addAll(nextAccepted);
            viewCenter = newViewCenter.immutable();
            return true;
        }

        private static List<ChunkPos> buildOrderedChunks(BlockPos targetPos, BlockPos viewCenter, int radius) {
            ChunkPos targetChunk = new ChunkPos(targetPos);
            ChunkPos center = new ChunkPos(viewCenter);
            Map<Long, ChunkPos> chunks = new LinkedHashMap<>();
            chunks.put(targetChunk.toLong(), targetChunk);
            for (int z = center.z - radius; z <= center.z + radius; z++) {
                for (int x = center.x - radius; x <= center.x + radius; x++) {
                    ChunkPos pos = new ChunkPos(x, z);
                    chunks.put(pos.toLong(), pos);
                }
            }

            List<ChunkPos> ordered = new ArrayList<>(chunks.values());
            ordered.sort(Comparator
                    .comparingInt((ChunkPos pos) -> pos.equals(targetChunk)
                            ? -1
                            : Math.max(Math.abs(pos.x - center.x), Math.abs(pos.z - center.z)))
                    .thenComparingInt(pos -> Math.abs(pos.x - center.x) + Math.abs(pos.z - center.z)));
            return ordered;
        }
    }

    private record RemoteViewKey(UUID playerId, BlockPos sourcePos) {
        private RemoteViewKey {
            sourcePos = sourcePos.immutable();
        }
    }
}
