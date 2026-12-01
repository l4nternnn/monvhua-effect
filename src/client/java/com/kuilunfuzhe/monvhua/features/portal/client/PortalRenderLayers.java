package com.kuilunfuzhe.monvhua.features.portal.client;

import com.kuilunfuzhe.monvhua.compat.PortalIrisCompat;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

public final class PortalRenderLayers {
    private static final int MAX_CACHED_LAYERS = 64;
    private static final RenderStateShard.TexturingStateShard IRIS_PORTAL_SURFACE_BYPASS = new RenderStateShard.TexturingStateShard(
            "monvhua_iris_portal_surface_bypass",
            PortalIrisCompat::beginPortalSurfaceRender,
            PortalIrisCompat::endPortalSurfaceRender
    );
    private static final Map<ResourceLocation, RenderType> SURFACE_LAYERS =
            new LinkedHashMap<>(16, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<ResourceLocation, RenderType> eldest) {
                    return size() > MAX_CACHED_LAYERS;
                }
            };

    private PortalRenderLayers() {
    }

    public static synchronized RenderType surface(ResourceLocation texture) {
        return SURFACE_LAYERS.computeIfAbsent(texture, PortalRenderLayers::createSurface);
    }

    private static RenderType createSurface(ResourceLocation texture) {
        return RenderType.create(
                "monvhua_portal_surface_" + Integer.toUnsignedString(texture.hashCode(), 36),
                RenderType.TRANSIENT_BUFFER_SIZE,
                false,
                true,
                PortalRenderPipelines.PORTAL_SURFACE,
                RenderType.CompositeState.builder()
                        .setTextureState(RenderStateShard.MultiTextureStateShard.builder().add(texture, false).build())
                        .setTexturingState(IRIS_PORTAL_SURFACE_BYPASS)
                        .createCompositeState(false)
        );
    }
}
