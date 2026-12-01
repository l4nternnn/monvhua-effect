package com.kuilunfuzhe.monvhua.renderer.worlddisplay;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.ResourceLocation;

final class WorldDisplayRenderPipelines {
    static final RenderPipeline CHEST = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET,
                            RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "pipeline/world_display_chest"))
                    .withVertexShader(ResourceLocation.withDefaultNamespace("core/entity"))
                    .withFragmentShader(ResourceLocation.withDefaultNamespace("core/entity"))
                    .withSampler("Sampler0")
                    .withoutBlend()
                    .withDepthWrite(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .withVertexFormat(DefaultVertexFormat.BLOCK,
                            VertexFormat.Mode.QUADS)
                    .build()
    );

    private WorldDisplayRenderPipelines() {
    }
}
