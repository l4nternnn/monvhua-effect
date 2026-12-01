package com.kuilunfuzhe.monvhua.renderer.block_hole_render;

import com.kuilunfuzhe.monvhua.features.block_hole.BlockHoleBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class BlockHoleBlockEntityRenderer implements BlockEntityRenderer<BlockHoleBlockEntity> {
    private static final Vec3 LOCAL_CENTER = new Vec3(0.5D, 1.5D, 0.5D);
    private static final double HALF_SIZE = 0.88D;

    @Override
    public void render(BlockHoleBlockEntity entity, float tickDelta, PoseStack matrices,
                       MultiBufferSource vertexConsumers, int light, int overlay, Vec3 cameraPos) {
        VertexConsumer vertices = vertexConsumers.getBuffer(BlockHoleRenderLayers.blockHole());
        Matrix4f matrix = matrices.last().pose();

        Vec3 centerWorld = Vec3.atLowerCornerOf(entity.getBlockPos()).add(LOCAL_CENTER);
        Vec3 toCamera = cameraPos.subtract(centerWorld);
        if (toCamera.lengthSqr() < 0.0001D) {
            toCamera = new Vec3(0.0D, 0.0D, 1.0D);
        }

        Vec3 normal = toCamera.normalize();
        Vec3 upReference = Math.abs(normal.y) > 0.96D ? new Vec3(0.0D, 0.0D, 1.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = upReference.cross(normal).normalize().scale(HALF_SIZE);
        Vec3 up = normal.cross(right.normalize()).normalize().scale(HALF_SIZE);

        renderQuad(matrix, vertices, LOCAL_CENTER, right, up);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 192;
    }

    private static void renderQuad(Matrix4f matrix, VertexConsumer vertices, Vec3 center, Vec3 right, Vec3 up) {
        Vec3 bottomLeft = center.subtract(right).subtract(up);
        Vec3 bottomRight = center.add(right).subtract(up);
        Vec3 topRight = center.add(right).add(up);
        Vec3 topLeft = center.subtract(right).add(up);

        vertex(matrix, vertices, bottomLeft, 0.0F, 1.0F);
        vertex(matrix, vertices, bottomRight, 1.0F, 1.0F);
        vertex(matrix, vertices, topRight, 1.0F, 0.0F);
        vertex(matrix, vertices, topLeft, 0.0F, 0.0F);
    }

    private static void vertex(Matrix4f matrix, VertexConsumer vertices, Vec3 pos, float u, float v) {
        vertices.addVertex(matrix, (float) pos.x, (float) pos.y, (float) pos.z).setUv(u, v);
    }
}
