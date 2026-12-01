package com.kuilunfuzhe.monvhua.renderer.block_hole_render;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.ResourceLocation;

public final class BlockHoleRenderPipelines {
    public static final RenderPipeline BLOCK_HOLE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "pipeline/block_hole"))
                    .withVertexShader(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "core/block_hole"))
                    .withFragmentShader(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "core/block_hole"))
                    .withSampler("Sampler0")
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private BlockHoleRenderPipelines() {
    }

    public static void initialize() {
    }
}
