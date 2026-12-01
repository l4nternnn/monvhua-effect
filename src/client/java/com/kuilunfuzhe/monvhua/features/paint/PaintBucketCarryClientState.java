package com.kuilunfuzhe.monvhua.features.paint;

import com.kuilunfuzhe.monvhua.item.paint.PaintItems;
import com.kuilunfuzhe.monvhua.features.paint.network.PaintOverlayPackets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class PaintBucketCarryClientState {
    private static final Map<Integer, CarriedBucket> CARRIED_BUCKETS = new ConcurrentHashMap<>();

    private PaintBucketCarryClientState() {
    }

    public static void initialize() {
        ClientPlayNetworking.registerGlobalReceiver(PaintOverlayPackets.PaintBucketCarryS2C.ID, (packet, context) ->
                context.client().execute(() -> apply(packet)));
    }

    public static void apply(PaintOverlayPackets.PaintBucketCarryS2C packet) {
        if (!packet.active()) {
            CARRIED_BUCKETS.remove(packet.entityId());
            return;
        }
        CARRIED_BUCKETS.put(packet.entityId(), new CarriedBucket(packet.filled(), packet.color()));
    }

    public static void render(WorldRenderContext context) {
        if (CARRIED_BUCKETS.isEmpty() || context.matrixStack() == null || context.consumers() == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return;
        }

        float tickProgress = context.tickCounter().getGameTimeDeltaPartialTick(true);
        Vec3 camera = context.camera().getPosition();
        for (Map.Entry<Integer, CarriedBucket> entry : CARRIED_BUCKETS.entrySet()) {
            Entity carrier = client.level.getEntity(entry.getKey());
            if (carrier != null) {
                renderBucket(client, context, carrier, entry.getValue(), tickProgress, camera);
            }
        }
    }

    private static void renderBucket(Minecraft client, WorldRenderContext context, Entity carrier, CarriedBucket carried, float tickProgress, Vec3 camera) {
        PoseStack matrices = context.matrixStack();
        Vec3 pos = carrier.getPosition(tickProgress);
        float yaw = carrier.getYRot(tickProgress);
        int light = LevelRenderer.getLightColor(client.level, carrier.blockPosition());

        matrices.pushPose();
        matrices.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
        matrices.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        matrices.translate(-0.5D, 0.72D, -0.62D);
        matrices.scale(0.82F, 0.82F, 0.82F);
        client.getBlockRenderer().renderSingleBlock(
                PaintItems.PAINT_BUCKET_BLOCK.defaultBlockState(),
                matrices,
                context.consumers(),
                light,
                OverlayTexture.NO_OVERLAY
        );
        if (carried.filled()) {
            renderPaintSurface(context, carried.color());
        }
        matrices.popPose();
    }

    private static void renderPaintSurface(WorldRenderContext context, int color) {
        var vertices = context.consumers().getBuffer(PaintRenderLayers.paintOverlay());
        var matrix = context.matrixStack().last().pose();
        int r = (color >>> 16) & 0xFF;
        int g = (color >>> 8) & 0xFF;
        int b = color & 0xFF;
        PaintBucketBlockEntityRenderer.vertex(vertices, matrix, 0.25F, 0.55F, 0.25F, r, g, b, 255);
        PaintBucketBlockEntityRenderer.vertex(vertices, matrix, 0.75F, 0.55F, 0.25F, r, g, b, 255);
        PaintBucketBlockEntityRenderer.vertex(vertices, matrix, 0.75F, 0.55F, 0.75F, r, g, b, 255);
        PaintBucketBlockEntityRenderer.vertex(vertices, matrix, 0.25F, 0.55F, 0.75F, r, g, b, 255);
    }

    private record CarriedBucket(boolean filled, int color) {
    }
}
