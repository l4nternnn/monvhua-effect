package com.kuilunfuzhe.monvhua.renderer.activity;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.ResourceLocation;

public final class UiActivityBubblePipelines {
    public static final RenderPipeline BUBBLE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "pipeline/ui_activity_bubble"))
                    .withVertexShader(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "core/ui_activity_bubble"))
                    .withFragmentShader(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "core/ui_activity_bubble"))
                    .withSampler("Sampler0")
                    .withSampler("Sampler1")
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
                    // The FBO stores straight-alpha pixels. Blending here would premultiply RGB,
                    // then the outer entity layer would apply alpha a second time.
                    .withoutBlend()
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    /**
     * Final overlay pass. It is deliberately a standalone pipeline so Iris never
     * classifies the bubble as an entity/translucent material and feeds it into bloom.
     */
    public static final RenderPipeline COMPOSITE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "pipeline/ui_activity_bubble_composite"))
                    .withVertexShader(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "core/ui_activity_bubble_composite"))
                    .withFragmentShader(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "core/ui_activity_bubble_composite"))
                    .withSampler("InSampler")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withCull(false)
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.TRIANGLES)
                    .build()
    );

    public static final RenderPipeline AVATAR_COMPOSITE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "pipeline/ui_activity_avatar_composite"))
                    .withVertexShader(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "core/ui_activity_avatar_composite"))
                    .withFragmentShader(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "core/ui_activity_avatar_composite"))
                    .withSampler("InSampler")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withCull(false)
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.TRIANGLES)
                    .build()
    );
    private UiActivityBubblePipelines() {
    }
}
