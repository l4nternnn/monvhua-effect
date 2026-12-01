package com.kuilunfuzhe.monvhua.features.paint;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

public final class PaintRenderLayers {
    private static final ResourceLocation WHITE_TEXTURE = ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");
    private static final RenderType PAINT_OVERLAY = RenderType.entityTranslucent(WHITE_TEXTURE);

    private PaintRenderLayers() {
    }

    public static RenderType paintOverlay() {
        return PAINT_OVERLAY;
    }
}
