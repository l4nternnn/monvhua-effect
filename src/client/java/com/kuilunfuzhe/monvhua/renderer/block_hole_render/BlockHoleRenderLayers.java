package com.kuilunfuzhe.monvhua.renderer.block_hole_render;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

public final class BlockHoleRenderLayers {
    private static final ResourceLocation LENS_TEXTURE = ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "textures/block/shader_use3.png");

    private static final RenderType BLOCK_HOLE = RenderType.create(
            "monvhua_block_hole",
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            true,
            BlockHoleRenderPipelines.BLOCK_HOLE,
            RenderType.CompositeState.builder()
                    .setTextureState(RenderStateShard.MultiTextureStateShard.builder().add(LENS_TEXTURE, false).build())
                    .createCompositeState(false)
    );

    private BlockHoleRenderLayers() {
    }

    public static RenderType blockHole() {
        return BLOCK_HOLE;
    }
}
