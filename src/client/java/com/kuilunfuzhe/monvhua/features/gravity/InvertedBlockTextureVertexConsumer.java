package com.kuilunfuzhe.monvhua.features.gravity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.model.BakedQuad;

public final class InvertedBlockTextureVertexConsumer implements VertexConsumer {
    private final VertexConsumer delegate;

    public InvertedBlockTextureVertexConsumer(VertexConsumer delegate) {
        this.delegate = delegate;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        delegate.addVertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        delegate.setColor(red, green, blue, alpha);
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        delegate.setUv(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        delegate.setUv1(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        delegate.setUv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        delegate.setNormal(x, y, z);
        return this;
    }

    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float normalX, float normalY, float normalZ) {
        delegate.addVertex(x, InvertedBlockQuadTransform.mirrorY(y), z, color, u, v, overlay, light, normalX, InvertedBlockQuadTransform.mirrorNormalY(normalY), normalZ);
    }

    @Override
    public void putBulkData(PoseStack.Pose matrixEntry, BakedQuad quad, float red, float green, float blue, float alpha, int light, int overlay) {
        delegate.putBulkData(matrixEntry, InvertedBlockQuadTransform.mirror(quad), red, green, blue, alpha, light, overlay);
    }

    @Override
    public void putBulkData(PoseStack.Pose matrixEntry, BakedQuad quad, float[] brightnesses, float red, float green, float blue, float alpha, int[] lights, int overlay, boolean useQuadColorData) {
        delegate.putBulkData(matrixEntry, InvertedBlockQuadTransform.mirror(quad), brightnesses, red, green, blue, alpha, lights, overlay, useQuadColorData);
    }
}
