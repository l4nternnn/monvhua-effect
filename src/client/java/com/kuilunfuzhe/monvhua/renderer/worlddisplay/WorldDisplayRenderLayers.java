package com.kuilunfuzhe.monvhua.renderer.worlddisplay;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

final class WorldDisplayRenderLayers {
    private static final Map<ResourceLocation, RenderType> CHEST_LAYERS = new HashMap<>();

    private WorldDisplayRenderLayers() {
    }

    static RenderType chest(ResourceLocation atlas) {
        return CHEST_LAYERS.computeIfAbsent(atlas, WorldDisplayRenderLayers::createChest);
    }

    private static RenderType createChest(ResourceLocation atlas) {
        return RenderType.create(
                "monvhua_world_display_chest_" + Integer.toUnsignedString(atlas.hashCode(), 36),
                RenderType.TRANSIENT_BUFFER_SIZE,
                false,
                true,
                WorldDisplayRenderPipelines.CHEST,
                RenderType.CompositeState.builder()
                        .setTextureState(RenderStateShard.MultiTextureStateShard.builder().add(atlas, false).build())
                        .createCompositeState(false)
        );
    }
}
