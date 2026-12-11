package com.kuilunfuzhe.monvhua.features.evil_eyes;

import com.kuilunfuzhe.monvhua.item.evil_eyes.ClairvoyanceItem;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.WallEyeHighlightS2C;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.WallEyeInteractC2S;
import com.kuilunfuzhe.monvhua.network.evil_eyes.WallEyePackets;
import com.kuilunfuzhe.monvhua.features.evil_eyes.watch.CameraWatchClientHandler;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class WallEyeClient {
    static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("monvhua", "textures/entity/wall_eye/wall_eye_v5.png");
    private static final Map<UUID, Visual> EYES = new HashMap<>();
    private static final Set<UUID> HIGHLIGHTED = new HashSet<>();
    private static ClientLevel level;
    private static WallEyePackets.Prepare pending;
    private static long prepareDeadline;
    private static long lightVersion;

    private WallEyeClient() {}

    public static void initialize() {
        WallEyeJournalScreen.register();
        WallEyeParasiteClient.initialize();
        ClientPlayNetworking.registerGlobalReceiver(WallEyePackets.Visible.ID, (packet, context) -> {
            ClientLevel current = context.client().level;
            syncWorld(current);
            if (current == null || !current.dimension().location().equals(packet.dimension())) return;
            Visual next = packet.surface() == null ? null : new Visual(packet.surface(), packet.owned());
            Visual previous = next == null ? EYES.remove(packet.eye()) : EYES.put(packet.eye(), next);
            if ((next != null && next.owned) || (previous != null && previous.owned)) lightVersion++;
        });
        ClientPlayNetworking.registerGlobalReceiver(WallEyeHighlightS2C.ID, (packet, context) -> {
            syncWorld(context.client().level);
            if (packet.visible()) HIGHLIGHTED.add(packet.entityId());
            else HIGHLIGHTED.remove(packet.entityId());
        });
        ClientPlayNetworking.registerGlobalReceiver(WallEyePackets.Prepare.ID, (packet, context) -> {
            syncWorld(context.client().level);
            if (level == null || !level.dimension().location().equals(packet.dimension())) return;
            pending = packet;
            prepareDeadline = level.getGameTime() + 70;
        });
        ClientPlayNetworking.registerGlobalReceiver(WallEyePackets.Start.ID, (packet, context) ->
                CameraWatchClientHandler.onWallEyeStart(packet.camera(), packet.yaw(), packet.pitch()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> syncWorld(null));
        ClientTickEvents.END_CLIENT_TICK.register(WallEyeClient::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(WallEyeClient::render);
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world != level || hand != InteractionHand.MAIN_HAND || !inMode() || player.isSpectator()
                    || CameraWatchClientHandler.isWallEyeActive()
                    || !ClairvoyanceGazeAlertClient.hasClairvoyanceInInventory(player)) return InteractionResult.PASS;
            if (player.isShiftKeyDown() && player.getItemInHand(hand).getItem() instanceof ClairvoyanceItem) {
                return InteractionResult.PASS;
            }
            for (var entry : EYES.entrySet()) {
                if (!entry.getValue().surface.matches(hit)) continue;
                if (!entry.getValue().owned || !ClientPlayNetworking.canSend(WallEyeInteractC2S.ID)) {
                    return InteractionResult.PASS;
                }
                ClientPlayNetworking.send(new WallEyeInteractC2S(entry.getKey()));
                return InteractionResult.CONSUME;
            }
            var held = player.getItemInHand(hand);
            if ((held.is(Items.BOOK) || held.getItem() instanceof ClairvoyanceItem)
                    && ClientPlayNetworking.canSend(WallEyePackets.Place.ID)) {
                ClientPlayNetworking.send(new WallEyePackets.Place(hit.getBlockPos(), hit.getDirection()));
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        });
    }

    public static boolean inMode() {
        return WallEyeSurface.VIEW_MODE.equals(Evil_EyesClient.getViewMode());
    }

    static long lightVersion() {
        return lightVersion;
    }

    static List<WallEyeSurface> ownLights(ClientLevel world) {
        if (world != level || !inMode()) return List.of();
        return EYES.values().stream().filter(Visual::owned).map(Visual::surface).toList();
    }

    public static boolean highlighted(Entity entity) {
        return inMode() && entity instanceof Player && entity.level() == level && HIGHLIGHTED.contains(entity.getUUID());
    }

    private static void syncWorld(ClientLevel current) {
        if (level == current) return;
        level = current;
        EYES.clear();
        lightVersion++;
        HIGHLIGHTED.clear();
        pending = null;
        if (CameraWatchClientHandler.isWallEyeActive()) CameraWatchClientHandler.onUnbind();
    }

    private static void tick(Minecraft client) {
        syncWorld(client.level);
        if (pending == null || level == null) return;
        BlockPos block = BlockPos.containing(pending.camera());
        boolean loaded = level.hasChunk(block.getX() >> 4, block.getZ() >> 4);
        if (!loaded && level.getGameTime() < prepareDeadline) return;
        if (ClientPlayNetworking.canSend(WallEyePackets.Ready.ID)) {
            ClientPlayNetworking.send(new WallEyePackets.Ready(pending.request(), loaded));
        }
        pending = null;
    }

    private static void render(WorldRenderContext context) {
        if (level == null || context.world() != level || EYES.isEmpty()
                || context.matrixStack() == null || context.consumers() == null) return;
        Vec3 camera = context.camera().getPosition();
        Matrix4f matrix = context.matrixStack().last().pose();
        VertexConsumer vertices = context.consumers().getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        for (var entry : EYES.entrySet()) {
            Visual visual = entry.getValue();
            Vec3 center = visual.surface.center().subtract(camera);
            Vec3 normal = visual.surface.normal();
            Vec3 up = normal.y == 0 ? new Vec3(0, 1, 0) : new Vec3(0, 0, -normal.y);
            Vec3 right = up.cross(normal).scale(WallEyeSurface.HALF_SIZE);
            // The 24x16 sprite is intentionally wide and slit-like; keep its world
            // height proportional to the source pixels while retaining the hit area.
            up = up.scale(WallEyeSurface.HALF_SIZE * (16.0 / 24.0));
            int frame = animationFrame(entry.getKey(), level.getGameTime());
            float u0 = frame / 8.0F;
            float u1 = (frame + 1) / 8.0F;
            vertex(vertices, matrix, center.subtract(right).add(up), normal, u0, 0);
            vertex(vertices, matrix, center.subtract(right).subtract(up), normal, u0, 1);
            vertex(vertices, matrix, center.add(right).subtract(up), normal, u1, 1);
            vertex(vertices, matrix, center.add(right).add(up), normal, u1, 0);
        }
    }

    static int animationFrame(UUID eye, long gameTime) {
        long seed = Integer.toUnsignedLong(eye.hashCode());
        int blink = Math.floorMod(gameTime + seed, 180);
        if (blink >= 150 && blink <= 154) {
            return switch (blink - 150) {
                case 1, 3 -> 5;
                case 2 -> 6;
                default -> 4;
            };
        }
        int gaze = Math.floorMod((int) ((gameTime + seed) / 24), 6);
        return switch (gaze) {
            case 1 -> 1;
            case 2 -> 2;
            case 3 -> 3;
            case 5 -> 7;
            default -> 0;
        };
    }

    static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 position, Vec3 normal, float u, float v) {
        vertices.addVertex(matrix, (float) position.x, (float) position.y, (float) position.z)
                .setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0).setNormal((float) normal.x, (float) normal.y, (float) normal.z);
    }

    private record Visual(WallEyeSurface surface, boolean owned) {}
}
