package com.kuilunfuzhe.monvhua.features.paint;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class PaintBucketBlockEntityRenderer implements BlockEntityRenderer<PaintBucketBlockEntity> {
    @Override
    public void render(PaintBucketBlockEntity entity, float tickDelta, PoseStack matrices,
                       MultiBufferSource vertexConsumers, int light, int overlay, Vec3 cameraPos) {
        if (!entity.isFilled()) {
            return;
        }
        VertexConsumer vertices = vertexConsumers.getBuffer(PaintRenderLayers.paintOverlay());
        Matrix4f matrix = matrices.last().pose();
        int color = entity.getColor();
        int r = (color >>> 16) & 0xFF;
        int g = (color >>> 8) & 0xFF;
        int b = color & 0xFF;
        int a = 255;

        float min = 0.25F;
        float max = 0.75F;
        float y = 0.55F;
        vertex(vertices, matrix, min, y, min, r, g, b, a);
        vertex(vertices, matrix, max, y, min, r, g, b, a);
        vertex(vertices, matrix, max, y, max, r, g, b, a);
        vertex(vertices, matrix, min, y, max, r, g, b, a);
    }

    public static void vertex(VertexConsumer vertices, Matrix4f matrix, float x, float y, float z, int r, int g, int b, int a) {
        vertices.addVertex(matrix, x, y, z)
                .setColor(r, g, b, a)
                .setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 1.0F, 0.0F);
    }
}
