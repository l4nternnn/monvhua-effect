package com.kuilunfuzhe.monvhua.features.dissolve.client;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

final class DissolveRenderLayers {
    private static final Map<ResourceLocation, RenderType> EDGE_LAYERS = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ResourceLocation, RenderType> eldest) {
            return size() > 64;
        }
    };

    private DissolveRenderLayers() {
    }

    static synchronized RenderType edge(ResourceLocation texture) {
        return EDGE_LAYERS.computeIfAbsent(texture, RenderType::entityTranslucent);
    }
}
