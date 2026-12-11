package com.kuilunfuzhe.monvhua.features.evil_eyes;

import com.kuilunfuzhe.monvhua.network.evil_eyes.WallEyeJournalPackets.Action;
import com.kuilunfuzhe.monvhua.network.evil_eyes.WallEyeJournalPackets.Operation;
import com.kuilunfuzhe.monvhua.network.evil_eyes.WallEyeJournalPackets.Row;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.kuilunfuzhe.monvhua.features.evil_eyes.watch.CameraWatchClientHandler;
import com.kuilunfuzhe.monvhua.features.forensics.viewport.EvidenceViewportFrame;
import com.kuilunfuzhe.monvhua.features.forensics.viewport.EvidenceViewportRenderState;
import com.kuilunfuzhe.monvhua.mixin.BodyPoseDrawContextAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.arguments.FloatArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class ClairvoyanceHologram {
    private static final int CAPTURE_BUDGET = 8192;
    private static final int TILE = HologramMesh.TILE_SIZE;
    private static final int BORDER = 1;
    private static final int MAP_WIDTH = 64;
    private static final int MAP_HEIGHT = 32;
    private static final int REFRESH_TICKS = 60;
    private static final int MAJOR_GRID_STEP = 4;
    private static final float GRID_WIDTH = 0.085f;
    private static final float CONTOUR_WIDTH = 0.11f;
    private static final float EDGE_WIDTH = 0.10f;
    private static final float ELEVATION_WEIGHT = 0.10f;
    private static final float DEFAULT_PITCH = 24f;
    private static final float PITCH_FOLLOW = 0.4f;
    private static final float MIN_PITCH = 18f;
    private static final float MAX_PITCH = 84f;
    private static final float DEFAULT_DISTANCE = 0.18f;
    private static final int BELOW = 28;
    private static final int ROOF = BELOW + 2;
    private static final int VERTICAL_REFRESH_THRESHOLD = 3;
    private static final int NEARBY_RADIUS = 8;
    private static final AABB MAP_BOUNDS = new AABB(0, 0, 0, MAP_WIDTH, MAP_HEIGHT, MAP_WIDTH);
    private static KeyMapping toggle;
    private static ClientLevel level;
    private static boolean enabled;
    private static Row tracked;
    private static WallEyeRoute route;
    private static long nextJournalRefresh;

    static boolean isEnabled() { return enabled; }

    static void toggle() {
        enabled = !enabled;
        route = null;
        nextJournalRefresh = 0;
    }

    static Row trackedRow() { return tracked; }

    static boolean isTracking(Row row) {
        return tracked != null && tracked.eye().equals(row.eye());
    }

    static void toggleTracking(Row row) {
        if (isTracking(row)) {
            tracked = null;
            route = null;
        } else {
            startTracking(row);
        }
    }

    static void startTracking(Row row) {
        if (!row.trackable()) return;
        tracked = row;
        enabled = true;
        route = null;
        nextJournalRefresh = 0;
    }

    static void updateTracking(List<Row> rows) {
        if (tracked == null) return;
        var next = rows.stream().filter(row -> row.trackable() && isTracking(row)).findFirst().orElse(null);
        if (next == null || !next.destination().equals(tracked.destination())
                || next.navigationFace() != tracked.navigationFace()) {
            route = null;
        }
        tracked = next;
    }
    private static float distanceMultiplier = 0.5f;
    private static boolean fog = true;
    private static boolean depthView = true;
    private static final java.util.Map<TileKey, Tile> tiles = new java.util.HashMap<>();
    private static final java.util.ArrayDeque<TileKey> updateQueue = new java.util.ArrayDeque<>();
    private static final LinkedHashSet<TileKey> nearbyUpdates = new LinkedHashSet<>();
    private static BlockPos previousPlayerCenter;
    private static boolean preferNearby = true;
    private static Capture capture;
    private static CompletableFuture<Tile> pending;
    private static TileKey pendingKey;
    private static BlockPos mapOrigin;
    private static List<TileKey> desiredTiles = List.of();
    private static long refreshAt;
    private static boolean previousFog = true;
    private static java.util.Set<Light> previousLights = java.util.Set.of();
    private ClairvoyanceHologram() {}

    public static void initialize() {
        toggle = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.monvhua.clairvoyance_hologram",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, "category.monvhua"));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(literal("clairvoyance_hologram_全息图")
                        .then(literal("distance_距离")
                                .executes(ctx -> {
                                    ctx.getSource().sendFeedback(distanceMessage());
                                    return 1;
                                })
                                .then(argument("multiplier", FloatArgumentType.floatArg(0.5f, 2f))
                                        .executes(ctx -> {
                                            distanceMultiplier = FloatArgumentType.getFloat(ctx, "multiplier");
                                            ctx.getSource().sendFeedback(distanceMessage());
                                            return 1;
                                        })))
                        .then(literal("style_样式")
                                .executes(ctx -> {
                                    ctx.getSource().sendFeedback(styleMessage());
                                    return 1;
                                })
                                .then(literal("grid").executes(ctx -> {
                                    depthView = false;
                                    ctx.getSource().sendFeedback(styleMessage());
                                    return 1;
                                }))
                                .then(literal("depth").executes(ctx -> {
                                    depthView = true;
                                    ctx.getSource().sendFeedback(styleMessage());
                                    return 1;
                                })))
                        .then(literal("fog_迷雾")
                                .executes(ctx -> {
                                    ctx.getSource().sendFeedback(fogMessage());
                                    return 1;
                                })
                                .then(literal("on").executes(ctx -> {
                                    setFog(true);
                                    ctx.getSource().sendFeedback(fogMessage());
                                    return 1;
                                }))
                                .then(literal("off").executes(ctx -> {
                                    setFog(false);
                                    ctx.getSource().sendFeedback(fogMessage());
                                    return 1;
                                })))));
        ClientTickEvents.END_CLIENT_TICK.register(ClairvoyanceHologram::tick);
        HudRenderCallback.EVENT.register((gui, delta) -> render(gui, delta.getGameTimeDeltaPartialTick(false)));
    }

    private static Component distanceMessage() {
        return Component.translatable("message.monvhua.clairvoyance_hologram.distance", distanceMultiplier);
    }

    private static Component styleMessage() {
        return Component.translatable(depthView ? "message.monvhua.clairvoyance_hologram.style_depth"
                : "message.monvhua.clairvoyance_hologram.style_grid");
    }

    private static Component fogMessage() {
        return Component.translatable(fog ? "message.monvhua.wall_eye.fog_on" : "message.monvhua.wall_eye.fog_off");
    }

    private static void setFog(boolean value) {
        // The next tick selectively invalidates tiles affected by this visibility change.
        fog = value;
        refreshAt = 0;
    }

    private static void tick(Minecraft client) {
        if (level != client.level) {
            level = client.level;
            enabled = false;
            tracked = null;
            route = null;
            nextJournalRefresh = 0;
            clearPreview();
        }
        boolean eligible = WallEyeClient.inMode() && level != null && client.player != null && client.player.isAlive()
                && !client.player.isSpectator() && ClairvoyanceGazeAlertClient.hasClairvoyanceInInventory(client.player);
        while (toggle.consumeClick()) {
            if (eligible && client.screen == null && localView(client)) toggle();
        }
        boolean journal = client.screen instanceof WallEyeJournalScreen;
        if (!eligible) {
            enabled = false;
            tracked = null;
            route = null;
        }
        boolean viewingMap = eligible && localView(client);
        boolean refreshJournal = viewingMap && (journal || tracked != null) && level.getGameTime() >= nextJournalRefresh;
        if (refreshJournal) {
            nextJournalRefresh = level.getGameTime() + 20;
            if (ClientPlayNetworking.canSend(Action.ID)) ClientPlayNetworking.send(new Action(Operation.REFRESH, null));
        }
        if (viewingMap && enabled && tracked != null && (refreshJournal || route == null))
            route = WallEyeRoute.find(level, client.player.blockPosition(), tracked.destination(), tracked.navigationFace());
        if (!eligible || !enabled || (!journal && client.screen != null)) {
            clearPreview();
            return;
        }
        if (!localView(client)) {
            clearPreview();
            return;
        }

        BlockPos center = client.player.blockPosition();
        long now = level.getGameTime();
        BlockPos nextOrigin = mapOrigin(center);
        if (!nextOrigin.equals(mapOrigin)) {
            BlockPos previousOrigin = mapOrigin;
            mapOrigin = nextOrigin;
            desiredTiles = tileKeys(mapOrigin);
            var desired = new HashSet<>(desiredTiles);
            var invalid = new HashSet<TileKey>();
            if (previousOrigin != null && previousOrigin.getY() != mapOrigin.getY()) {
                for (TileKey key : desiredTiles) {
                    if (!key.sampleHeight(previousOrigin.getY()).equals(key.sampleHeight(mapOrigin.getY()))) {
                        invalid.add(key);
                    }
                }
            }
            tiles.keySet().removeIf(key -> !desired.contains(key) || invalid.contains(key));
            updateQueue.removeIf(key -> !desired.contains(key));
            nearbyUpdates.removeIf(key -> !desired.contains(key));
            if (pending != null && (!desired.contains(pendingKey) || invalid.contains(pendingKey))) {
                pending.cancel(false);
                pending = null;
                pendingKey = null;
            }
            if (capture != null && (!desired.contains(capture.key) || invalid.contains(capture.key))) capture = null;
            for (TileKey key : desiredTiles) {
                if (!tiles.containsKey(key) && (capture == null || !key.equals(capture.key))
                        && !key.equals(pendingKey) && !updateQueue.contains(key)
                        && !nearbyUpdates.contains(key)) updateQueue.addLast(key);
            }
        }

        var currentLights = new HashSet<Light>();
        if (fog) {
            for (var surface : WallEyeClient.ownLights(level)) currentLights.add(new Light(surface));
            for (var point : WallEyeParasiteClient.lights()) currentLights.add(new Light(point, Vec3.ZERO, 8));
        }
        boolean fogChanged = fog != previousFog;
        boolean lightsChanged = fog && !currentLights.equals(previousLights);
        if (fogChanged || lightsChanged) {
            // Invalidate only tiles intersected by a changed eye's reveal volume.
            var affected = new HashSet<TileKey>();
            if (fogChanged) affected.addAll(desiredTiles);
            else {
                java.util.Set<Light> changed = new java.util.HashSet<>(previousLights);
                changed.addAll(currentLights);
                java.util.Set<Light> common = new java.util.HashSet<>(previousLights);
                common.retainAll(currentLights);
                changed.removeAll(common);
                for (TileKey key : desiredTiles) {
                    AABB bounds = tileBounds(key);
                    if (changed.stream().anyMatch(surface -> bounds.inflate(surface.radius() + BORDER)
                            .contains(surface.center()))) affected.add(key);
                }
            }
            tiles.keySet().removeIf(affected::contains);
            updateQueue.removeIf(affected::contains);
            if (pending != null && affected.contains(pendingKey)) {
                pending.cancel(false);
                pending = null;
                pendingKey = null;
            }
            if (capture != null && affected.contains(capture.key)) capture = null;
            for (TileKey key : desiredTiles) {
                if (affected.contains(key)) updateQueue.addLast(key);
            }
        }
        previousFog = fog;
        previousLights = currentLights;

        if (!center.equals(previousPlayerCenter)) {
            Vec3 currentCenter = Vec3.atCenterOf(center);
            Vec3 oldCenter = previousPlayerCenter == null ? null : Vec3.atCenterOf(previousPlayerCenter);
            for (TileKey key : desiredTiles) {
                AABB bounds = tileBounds(key);
                if (bounds.distanceToSqr(currentCenter) <= NEARBY_RADIUS * NEARBY_RADIUS
                        || (oldCenter != null && bounds.distanceToSqr(oldCenter) <= NEARBY_RADIUS * NEARBY_RADIUS)) {
                    // Leave in-flight captures alone. The queued follow-up uses the latest player position.
                    nearbyUpdates.add(key);
                    updateQueue.remove(key);
                }
            }
            previousPlayerCenter = center;
        }

        if (pending != null && pending.isDone()) {
            Tile result = pending.getNow(null);
            if (result != null && pendingKey != null) {
                Tile previous = tiles.get(pendingKey);
                if (previous == null || previous.contentHash != result.contentHash) {
                    tiles.put(pendingKey, result);
                    if (previous != null) {
                        for (TileKey neighbor : neighbors(pendingKey)) {
                            if (tiles.containsKey(neighbor) && !updateQueue.contains(neighbor)
                                    && !nearbyUpdates.contains(neighbor))
                                updateQueue.addLast(neighbor);
                        }
                    }
                }
            }
            pending = null;
            pendingKey = null;
            refreshAt = now + REFRESH_TICKS;
        }

        if (capture == null && pending == null) {
            TileKey key = null;
            // Give nearby terrain the next slot, while allowing other tiles to progress during sustained movement.
            if (!nearbyUpdates.isEmpty() && (preferNearby || updateQueue.isEmpty())) {
                var next = nearbyUpdates.iterator();
                key = next.next();
                next.remove();
                updateQueue.remove(key);
                preferNearby = false;
            } else if (!updateQueue.isEmpty()) {
                key = updateQueue.removeFirst();
                nearbyUpdates.remove(key);
                preferNearby = true;
            } else if (now >= refreshAt && !desiredTiles.isEmpty()) {
                // Re-sample one tile per interval to pick up nearby block edits.
                key = desiredTiles.get(Math.floorMod((int) (now / REFRESH_TICKS), desiredTiles.size()));
            }
            if (key != null) capture = new Capture(key, mapOrigin.getY(), center, fog ? currentLights : null);
        }
        if (capture != null && capture.read(level)) {
            Capture completed = capture;
            capture = null;
            pendingKey = completed.key;
            pending = CompletableFuture.supplyAsync(completed::build, Util.backgroundExecutor()).exceptionally(error -> {
                LoggerFactory.getLogger(ClairvoyanceHologram.class).error("Failed to mesh clairvoyance tile", error);
                return null;
            });
        }
    }

    private static BlockPos mapOrigin(BlockPos center) {
        int bottomY = center.getY() - BELOW;
        if (mapOrigin != null && Math.abs(bottomY - mapOrigin.getY()) <= VERTICAL_REFRESH_THRESHOLD) {
            bottomY = mapOrigin.getY();
        }
        return new BlockPos(Math.floorDiv(center.getX(), TILE) * TILE - MAP_WIDTH / 2,
                bottomY,
                Math.floorDiv(center.getZ(), TILE) * TILE - MAP_WIDTH / 2);
    }

    private static List<TileKey> tileKeys(BlockPos origin) {
        List<TileKey> keys = new ArrayList<>(64);
        int firstY = Math.floorDiv(origin.getY(), TILE) * TILE;
        int top = origin.getY() + BELOW + VERTICAL_REFRESH_THRESHOLD + NEARBY_RADIUS + 1;
        for (int y = firstY; y < top; y += TILE)
            for (int z = 0; z < MAP_WIDTH / TILE; z++)
                for (int x = 0; x < MAP_WIDTH / TILE; x++)
                    keys.add(new TileKey(new BlockPos(origin.getX() + x * TILE, y, origin.getZ() + z * TILE)));
        double centerX = MAP_WIDTH * 0.5;
        double centerY = BELOW;
        double centerZ = MAP_WIDTH * 0.5;
        keys.sort(java.util.Comparator.comparingDouble(key -> {
            double dx = key.origin.getX() + TILE * 0.5 - origin.getX() - centerX;
            double dy = key.origin.getY() + TILE * 0.5 - origin.getY() - centerY;
            double dz = key.origin.getZ() + TILE * 0.5 - origin.getZ() - centerZ;
            return dx * dx + dy * dy + dz * dz;
        }));
        return keys;
    }

    private static AABB tileBounds(TileKey key) {
        return new AABB(Vec3.atLowerCornerOf(key.origin),
                Vec3.atLowerCornerOf(key.origin.offset(TILE, TILE, TILE))).inflate(BORDER);
    }

    private static List<TileKey> neighbors(TileKey key) {
        List<TileKey> result = new ArrayList<>(26);
        for (int y = -1; y <= 1; y++)
            for (int z = -1; z <= 1; z++)
                for (int x = -1; x <= 1; x++)
                    if (x != 0 || y != 0 || z != 0)
                        result.add(new TileKey(key.origin.offset(x * TILE, y * TILE, z * TILE)));
        return result;
    }

    private static boolean localView(Minecraft client) {
        return client.getCameraEntity() == client.player && !CameraWatchClientHandler.isWallEyeActive();
    }

    private static void clearPreview() {
        capture = null;
        if (pending != null) pending.cancel(false);
        pending = null;
        tiles.clear();
        updateQueue.clear();
        nearbyUpdates.clear();
        previousPlayerCenter = null;
        preferNearby = true;
        desiredTiles = List.of();
        pendingKey = null;
        mapOrigin = null;
        refreshAt = 0;
    }

    private static void render(GuiGraphics gui, float partialTick) {
        Minecraft client = Minecraft.getInstance();
        if (!enabled || !WallEyeClient.inMode() || client.level != level || client.screen != null || client.player == null
                || client.options.hideGui || !localView(client)) return;

        int width = Math.min(gui.guiWidth() - 16, Math.clamp(gui.guiWidth() * 2 / 5, 100, 216));
        int height = Math.min(gui.guiHeight() / 3, width * 5 / 8);
        if (width < 20 || height < 20) return;
        int left = (gui.guiWidth() - width) / 2;
        int top = Math.min(gui.guiHeight() * 11 / 20, gui.guiHeight() - 44 - height);
        renderMap(gui, partialTick, left, top, width, height, null);
    }

    static void renderMap(GuiGraphics gui, float partialTick, int left, int top, int width, int height, BlockPos marker) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level != level || !localView(client)) return;
        int right = left + width;
        int bottom = top + height;
        boolean depth = depthView;
        int cornerColor = depth ? 0xB3DFDFDF : 0xB366F4FF;
        gui.fill(left, top, left + 16, top + 1, cornerColor);
        gui.fill(right - 16, top, right, top + 1, cornerColor);
        gui.fill(left, bottom - 1, right, bottom, depth ? 0x54DFDFDF : 0x544CE5FC);

        Vec3 position = client.player.getPosition(partialTick);
        if (mapOrigin != null
                && position.distanceToSqr(Vec3.atBottomCenterOf(mapOrigin.offset(MAP_WIDTH / 2, BELOW, MAP_WIDTH / 2))) < 24 * 24) {
            Vector3f center = new Vector3f((float) (position.x - mapOrigin.getX()),
                    (float) (position.y - mapOrigin.getY()), (float) (position.z - mapOrigin.getZ()));
            var camera = client.gameRenderer.getMainCamera();
            float pitch = Math.clamp(DEFAULT_PITCH + camera.getXRot() * PITCH_FOLLOW, MIN_PITCH, MAX_PITCH);
            EvidenceViewportFrame frame = new EvidenceViewportFrame(left, top, width, height, MAP_BOUNDS,
                    180 - camera.getYRot(), pitch, center, DEFAULT_DISTANCE * distanceMultiplier);
            Matrix4f projection = frame.projection();
            float focalX = projection.m00() * width * 0.5f;
            float focalY = projection.m11() * height * 0.5f;
            Matrix3x2f pose = new Matrix3x2f(gui.pose());
            ScreenRectangle clip = new ScreenRectangle(left, top, width, height).transformMaxBounds(pose);
            if (!tiles.isEmpty()) ((BodyPoseDrawContextAccessor) gui).monvhua$getPoseGuiState().submitPicturesInPictureState(
                    new EvidenceViewportRenderState(left, top, right, bottom, pose, clip, frame,
                            (matrices, consumers) -> {
                                VertexConsumer buffer = consumers.getBuffer(RenderType.debugQuads());
                                for (var entry : tiles.entrySet()) {
                                    BlockPos tileOrigin = entry.getKey().origin;
                                    Vector3f offset = new Vector3f(tileOrigin.getX() - mapOrigin.getX(),
                                            tileOrigin.getY() - mapOrigin.getY(), tileOrigin.getZ() - mapOrigin.getZ());
                                    drawMesh(entry.getValue().mesh, center, offset, matrices.last().pose(), buffer, depth,
                                            tileOrigin.getY(), focalX, focalY);
                                }
                            },
                            depth ? EvidenceViewportRenderState.Composite.HOLOGRAM_DEPTH
                                    : EvidenceViewportRenderState.Composite.HOLOGRAM_GRID));
            gui.nextStratum();
            if (route != null && tracked != null)
                HologramRouteStroke.render(gui, clip, frame, mapOrigin, position, route, true);
            if (tracked != null && tracked.partner() != null) {
                BlockPos partner = tracked.partner();
                var point = frame.project(new Vector3f(partner.getX() + .5f - mapOrigin.getX(),
                        partner.getY() + .5f - mapOrigin.getY(), partner.getZ() + .5f - mapOrigin.getZ()));
                if (point != null) gui.renderOutline(Math.round(point.x()) - 3, Math.round(point.y()) - 3,
                        7, 7, 0xFFFF535C);
            }
            if (marker != null) {
                var point = frame.project(new Vector3f(marker.getX() + .5f - mapOrigin.getX(),
                        marker.getY() + .5f - mapOrigin.getY(), marker.getZ() + .5f - mapOrigin.getZ()));
                if (point != null) {
                    int x = Math.round(point.x()), y = Math.round(point.y());
                    gui.fill(x - 2, y - 2, x + 3, y + 3, 0xFFD86565);
                }
            }
        }
        int midX = (left + right) / 2;
        int midY = (top + bottom) / 2;
        int markerColor = depth ? 0xFFFFFFFF : 0xFFB7FFFF;
        gui.fill(midX, midY - 6, midX + 1, midY - 4, markerColor);
        gui.fill(midX - 1, midY - 4, midX + 2, midY - 2, markerColor);
        gui.fill(midX - 2, midY - 2, midX + 3, midY, markerColor);
    }

    private enum Stroke {
        SURFACE(0), GRID(0.012f), CONTOUR(0.018f), EDGE(0.025f);

        final float lift;

        Stroke(float lift) {
            this.lift = lift;
        }
    }

    private static void drawMesh(HologramMesh mesh, Vector3f center, Vector3f tileOffset,
                                 Matrix4f matrix, VertexConsumer vertices, boolean depth,
                                 int originY, float focalX, float focalY) {
        DepthShading shading = depth ? new DepthShading(matrix) : null;
        for (HologramMesh.Face face : mesh.faces()) {
            quad(vertices, matrix, center, tileOffset, face, 0, 0, face.width(), face.height(), Stroke.SURFACE, 1f, shading);
        }

        // Overlays only face the camera. This also keeps lines on thin terrain from bleeding through its back.
        Vector3f eye = matrix.originAffine(new Vector3f()).sub(tileOffset);
        Vector3f faceCenter = new Vector3f();
        for (HologramMesh.Face face : mesh.faces()) {
            if (!facesCamera(face, eye)) continue;
            boolean uIsHeight = face.axis() == 0;
            boolean vIsHeight = face.axis() == 2;
            if (!depth) {
                float u = face.u() + face.width() * 0.5f;
                float v = face.v() + face.height() * 0.5f;
                float plane = face.plane();
                matrix.transformPosition((face.axis() == 0 ? plane : face.axis() == 1 ? v : u) + tileOffset.x,
                        (face.axis() == 0 ? u : face.axis() == 1 ? plane : v) + tileOffset.y,
                        (face.axis() == 0 ? v : face.axis() == 1 ? u : plane) + tileOffset.z, faceCenter);
                float fineFade = gridFade(matrix, face.axis(), faceCenter, focalX, focalY, mesh.cellSize());
                if (!uIsHeight) drawGrid(vertices, matrix, center, tileOffset, face, false, mesh.cellSize(), fineFade);
                if (!vIsHeight) drawGrid(vertices, matrix, center, tileOffset, face, true, mesh.cellSize(), fineFade);
                if (uIsHeight) drawMinorGrid(vertices, matrix, center, tileOffset, face, false, mesh.cellSize(), fineFade, originY);
                if (vIsHeight) drawMinorGrid(vertices, matrix, center, tileOffset, face, true, mesh.cellSize(), fineFade, originY);
            }

            if (uIsHeight || vIsHeight) {
                boolean alongU = vIsHeight;
                int start = originY + (alongU ? face.v() : face.u());
                int width = alongU ? face.height() : face.width();
                for (int offset = Math.floorMod(-start, MAJOR_GRID_STEP); offset <= width; offset += MAJOR_GRID_STEP) {
                    stripe(vertices, matrix, center, tileOffset, face, alongU, offset, CONTOUR_WIDTH,
                            0, alongU ? face.width() : face.height(), Stroke.CONTOUR, 1f, shading);
                }
            }
        }

        if (depth) {
            for (HologramMesh.Edge edge : mesh.edges()) {
                HologramMesh.Face face = edge.face();
                if (!facesCamera(face, eye)) continue;
                float offset = edge.highSide() ? (edge.alongU() ? face.height() : face.width()) : 0;
                stripe(vertices, matrix, center, tileOffset, face, edge.alongU(), offset, EDGE_WIDTH * 2,
                        edge.start(), edge.end(), Stroke.EDGE, 1f, shading);
            }
        }
    }

    private static boolean facesCamera(HologramMesh.Face face, Vector3f eye) {
        return (eye.get(face.axis()) - face.plane()) * face.sign() > 0;
    }

    private static void drawGrid(VertexConsumer vertices, Matrix4f matrix, Vector3f center, Vector3f tileOffset, HologramMesh.Face face,
                                 boolean alongU, int step, float fineFade) {
        int start = alongU ? face.v() : face.u();
        int width = alongU ? face.height() : face.width();
        int length = alongU ? face.width() : face.height();
        int spacing = fineFade > 0 ? step : MAJOR_GRID_STEP;
        for (int offset = Math.floorMod(-start, spacing); offset <= width; offset += spacing) {
            boolean major = Math.floorMod(start + offset + (int) tileOffset.get(alongU ? 2 : 0), MAJOR_GRID_STEP) == 0;
            stripe(vertices, matrix, center, tileOffset, face, alongU, offset, GRID_WIDTH, 0, length,
                    Stroke.GRID, major ? 0.30f : 0.42f * fineFade, null);
        }
    }

    private static void drawMinorGrid(VertexConsumer vertices, Matrix4f matrix, Vector3f center, Vector3f tileOffset, HologramMesh.Face face,
                                      boolean alongU, int step, float fineFade, int originY) {
        if (fineFade <= 0) return;
        int worldStart = originY + (alongU ? face.v() : face.u());
        int width = alongU ? face.height() : face.width();
        int length = alongU ? face.width() : face.height();
        for (int offset = 0; offset <= width; offset += step) {
            if (Math.floorMod(worldStart + offset, MAJOR_GRID_STEP) == 0) continue;
            stripe(vertices, matrix, center, tileOffset, face, alongU, offset, GRID_WIDTH, 0, length,
                    Stroke.GRID, 0.42f * fineFade, null);
        }
    }

    // Project the face tangents at its center and use the smaller perpendicular grid spacing in GUI pixels.
    private static float gridFade(Matrix4f view, int axis, Vector3f center, float focalX, float focalY, int step) {
        float depth = -center.z;
        if (depth <= 0.01f) return 0f;
        int u = (axis + 1) % 3;
        int v = (axis + 2) % 3;
        float ux = (view.get(u, 0) + center.x / depth * view.get(u, 2)) * focalX / depth;
        float uy = (view.get(u, 1) + center.y / depth * view.get(u, 2)) * focalY / depth;
        float vx = (view.get(v, 0) + center.x / depth * view.get(v, 2)) * focalX / depth;
        float vy = (view.get(v, 1) + center.y / depth * view.get(v, 2)) * focalY / depth;
        float longer = Math.max(ux * ux + uy * uy, vx * vx + vy * vy);
        if (longer == 0) return 0f;
        float pixels = step * Math.abs(ux * vy - uy * vx) / (float) Math.sqrt(longer);
        return Math.clamp((pixels - 6f) / 2f, 0f, 1f);
    }

    private static void stripe(VertexConsumer vertices, Matrix4f matrix, Vector3f center, Vector3f tileOffset, HologramMesh.Face face,
                               boolean alongU, float offset, float width, int start, int end,
                               Stroke stroke, float opacity, DepthShading shading) {
        float half = width * 0.5f;
        float low = Math.max(0, offset - half);
        float high = Math.min(alongU ? face.height() : face.width(), offset + half);
        if (alongU) {
            quad(vertices, matrix, center, tileOffset, face, start, low, end, high, stroke, opacity, shading);
        } else {
            quad(vertices, matrix, center, tileOffset, face, low, start, high, end, stroke, opacity, shading);
        }
    }

    private static void quad(VertexConsumer vertices, Matrix4f matrix, Vector3f center, Vector3f tileOffset, HologramMesh.Face face,
                             float u0, float v0, float u1, float v1, Stroke stroke, float opacity, DepthShading shading) {
        vertex(vertices, matrix, center, tileOffset, face, u0, v0, stroke, opacity, shading);
        if (face.sign() > 0) {
            vertex(vertices, matrix, center, tileOffset, face, u1, v0, stroke, opacity, shading);
            vertex(vertices, matrix, center, tileOffset, face, u1, v1, stroke, opacity, shading);
            vertex(vertices, matrix, center, tileOffset, face, u0, v1, stroke, opacity, shading);
        } else {
            vertex(vertices, matrix, center, tileOffset, face, u0, v1, stroke, opacity, shading);
            vertex(vertices, matrix, center, tileOffset, face, u1, v1, stroke, opacity, shading);
            vertex(vertices, matrix, center, tileOffset, face, u1, v0, stroke, opacity, shading);
        }
    }

    private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vector3f center, Vector3f tileOffset,
                               HologramMesh.Face face, float offsetU, float offsetV,
                               Stroke stroke, float opacity, DepthShading shading) {
        float u = face.u() + offsetU;
        float v = face.v() + offsetV;
        float plane = face.plane();
        float x = (face.axis() == 0 ? plane : face.axis() == 1 ? v : u) + tileOffset.x;
        float y = (face.axis() == 0 ? u : face.axis() == 1 ? plane : v) + tileOffset.y;
        float z = (face.axis() == 0 ? v : face.axis() == 1 ? u : plane) + tileOffset.z;
        float elevation = Math.clamp(y / ROOF, 0f, 1f);
        // Fixed world-space light keeps the same wall bright as the viewer turns.
        float lightDirection = switch (face.axis()) {
            case 0 -> -0.43f;
            case 1 -> 0.86f;
            default -> -0.28f;
        };
        float faceLight = 0.5f + 0.5f * lightDirection * face.sign();
        float lift = stroke.lift * face.sign();
        VertexConsumer vertex = vertices.addVertex(matrix, x + (face.axis() == 0 ? lift : 0),
                y + (face.axis() == 1 ? lift : 0), z + (face.axis() == 2 ? lift : 0));
        if (shading != null) {
            float brightness = 0.58f * faceLight + 0.32f * shading.normalizedDepth(x, y, z)
                    + ELEVATION_WEIGHT * elevation;
            float tone = switch (stroke) {
                case EDGE -> 0.66f;
                case CONTOUR -> 0.86f;
                default -> 1f;
            };
            int gray = Math.round((32 + brightness * 216) * tone);
            vertex.setColor(gray, gray, gray, 255);
            return;
        }
        float distance = Math.max(Math.abs(x - center.x), Math.abs(z - center.z));
        float strength = Math.clamp(1.4f - distance / 30f, 0.15f, 1f);
        float light = (0.5f + faceLight * 0.5f) * (1f - ELEVATION_WEIGHT + elevation * ELEVATION_WEIGHT);
        int green = face.material() == 3 ? 88 : face.material() == 2 ? 150 : 122;
        if (stroke == Stroke.SURFACE) {
            vertex.setColor((int) (12 * light), (int) (green * light),
                    (int) (160 * light), (int) (strength * 150));
        } else {
            float glow = 0.35f + light * 0.65f;
            float alpha = stroke == Stroke.CONTOUR ? 0.36f : opacity;
            vertex.setColor((int) (91 * glow), (int) (247 * glow),
                    (int) (255 * glow), (int) (strength * 240 * alpha));
        }
    }

    private record DepthShading(float viewX, float viewY, float viewZ, float farZ, float depthSpan) {
        DepthShading(Matrix4f view) {
            this(view.m02(), view.m12(), view.m22(),
                    Math.min(0, view.m02() * MAP_WIDTH)
                            + Math.min(0, view.m12() * MAP_HEIGHT)
                            + Math.min(0, view.m22() * MAP_WIDTH),
                    Math.abs(view.m02()) * MAP_WIDTH
                            + Math.abs(view.m12()) * MAP_HEIGHT
                            + Math.abs(view.m22()) * MAP_WIDTH);
        }

        float normalizedDepth(float x, float y, float z) {
            // Camera-space Z grows toward the camera. Translation cancels against the far edge.
            float viewZAtVertex = viewX * x + viewY * y + viewZ * z;
            return Math.clamp((viewZAtVertex - farZ) / depthSpan, 0f, 1f);
        }
    }

    private record TileKey(BlockPos origin) {
        SampleHeight sampleHeight(int bottomY) {
            // The halo participates in both surface visibility and edge continuity.
            return new SampleHeight(Math.max(bottomY, origin.getY() - BORDER),
                    Math.min(bottomY + ROOF, origin.getY() + TILE + BORDER));
        }
    }

    private record SampleHeight(int bottom, int top) {}
    private record Tile(HologramMesh mesh, int contentHash) {}

    private record Light(Vec3 center, Vec3 normal, int radius) {
        Light(WallEyeSurface surface) { this(surface.center(), surface.normal(), WallEyeSurface.LIGHT_RADIUS); }
        boolean reveals(int x, int y, int z) {
            double dx = x + 0.5 - center.x, dy = y + 0.5 - center.y, dz = z + 0.5 - center.z;
            return dx * normal.x + dy * normal.y + dz * normal.z >= -0.51
                    && dx * dx + dy * dy + dz * dz <= radius * radius;
        }
    }

    private static final class Capture {
        private final TileKey key;
        private final BlockPos origin;
        private final List<Light> lights;
        private final SampleHeight height;
        private final BlockPos playerCenter;
        private static final int PADDED = TILE + BORDER * 2;
        private final byte[] voxels = new byte[PADDED * PADDED * PADDED];
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        private int next;

        Capture(TileKey key, int bottomY, BlockPos playerCenter, java.util.Set<Light> surfaces) {
            this.key = key;
            this.origin = key.origin.offset(-BORDER, -BORDER, -BORDER);
            this.height = key.sampleHeight(bottomY);
            AABB tileBounds = tileBounds(key);
            this.playerCenter = tileBounds.distanceToSqr(Vec3.atCenterOf(playerCenter))
                    <= NEARBY_RADIUS * NEARBY_RADIUS ? playerCenter : null;
            this.lights = surfaces == null ? null : surfaces.stream()
                    .filter(light -> tileBounds.inflate(light.radius + BORDER).contains(light.center)).toList();
        }

        boolean revealed(int x, int y, int z) {
            if (lights == null) return true;
            for (Light light : lights) if (light.reveals(x, y, z)) return true;
            return false;
        }

        private boolean nearby(int x, int y, int z) {
            if (playerCenter == null) return false;
            int dx = x - playerCenter.getX();
            int dy = y - playerCenter.getY();
            int dz = z - playerCenter.getZ();
            return dx * dx + dy * dy + dz * dz <= NEARBY_RADIUS * NEARBY_RADIUS;
        }

        boolean read(ClientLevel world) {
            int width = PADDED;
            int slice = width * width;
            int end = Math.min(voxels.length, next + CAPTURE_BUDGET);
            while (next < end) {
                int x = origin.getX() + next % width;
                int z = origin.getZ() + next / width % width;
                int y = origin.getY() + next / slice;
                int run = Math.min(Math.min(16 - (x & 15), width - next % width), end - next);
                boolean insideWindow = y >= height.bottom && y < height.top;
                if (world.isOutsideBuildHeight(y) || (!insideWindow && (playerCenter == null
                        || Math.abs(y - playerCenter.getY()) > NEARBY_RADIUS))) {
                    next += run;
                    continue;
                }
                LevelChunk chunk = world.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
                for (int offset = 0; offset < run; offset++) {
                    int blockX = x + offset;
                    boolean nearby = nearby(blockX, y, z);
                    if (!insideWindow && !nearby) continue;
                    voxels[next + offset] = !nearby && !revealed(blockX, y, z) ? HologramMesh.HIDDEN
                            : chunk != null ? material(chunk.getBlockState(cursor.set(blockX, y, z))) : 0;
                }
                next += run;
            }
            return next >= voxels.length;
        }

        Tile build() {
            int hash = java.util.Arrays.hashCode(voxels);
            return new Tile(HologramMesh.buildTile(voxels, PADDED, BORDER), hash);
        }

        private static byte material(BlockState state) {
            if (state.blocksMotion()) return (byte) (state.is(BlockTags.LEAVES) ? 2 : 1);
            return (byte) (state.getFluidState().is(FluidTags.WATER) ? 3 : 0);
        }
    }
}
