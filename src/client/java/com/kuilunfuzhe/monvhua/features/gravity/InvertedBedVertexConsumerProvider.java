package com.kuilunfuzhe.monvhua.features.gravity;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

public final class InvertedBedVertexConsumerProvider implements MultiBufferSource {
    private final MultiBufferSource delegate;

    public InvertedBedVertexConsumerProvider(MultiBufferSource delegate) {
        this.delegate = delegate;
    }

    @Override
    public VertexConsumer getBuffer(RenderType layer) {
        return new InvertedBedVertexConsumer(delegate.getBuffer(layer));
    }
}
