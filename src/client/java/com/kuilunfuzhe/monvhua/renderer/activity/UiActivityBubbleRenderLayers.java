package com.kuilunfuzhe.monvhua.renderer.activity;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

public final class UiActivityBubbleRenderLayers {
    private static final ResourceLocation DEFAULT_TEXTURE = ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");
    private static final ResourceLocation MAGIC_FONT_TEXTURE = ResourceLocation.withDefaultNamespace("textures/font/ascii_sga.png");
    private static final Map<ResourceLocation, RenderType> LAYERS = new HashMap<>();

    private UiActivityBubbleRenderLayers() {
    }

    public static RenderType bubble() {
        return bubble(DEFAULT_TEXTURE);
    }

    public static RenderType bubble(ResourceLocation texture) {
        ResourceLocation resolved = texture == null ? DEFAULT_TEXTURE : texture;
        return LAYERS.computeIfAbsent(resolved, UiActivityBubbleRenderLayers::create);
    }

    private static RenderType create(ResourceLocation texture) {
        return RenderType.create(
                "monvhua_ui_activity_bubble_" + Integer.toUnsignedString(texture.hashCode(), 36),
                RenderType.TRANSIENT_BUFFER_SIZE,
                false,
                true,
                UiActivityBubblePipelines.BUBBLE,
                RenderType.CompositeState.builder()
                        .setTextureState(RenderStateShard.MultiTextureStateShard.builder()
                                .add(texture, false)
                                .add(MAGIC_FONT_TEXTURE, false)
                                .build())
                        .createCompositeState(false)
        );
    }
}
