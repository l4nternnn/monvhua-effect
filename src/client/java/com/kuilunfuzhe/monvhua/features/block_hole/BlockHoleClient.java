package com.kuilunfuzhe.monvhua.features.block_hole;

import com.kuilunfuzhe.monvhua.features.block_hole.BlockHoleBlockEntities;
import com.kuilunfuzhe.monvhua.renderer.block_hole_render.BlockHoleBlockEntityRenderer;
import com.kuilunfuzhe.monvhua.renderer.block_hole_render.BlockHoleRenderPipelines;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public final class BlockHoleClient {
    private static boolean registered;

    private BlockHoleClient() {
    }

    public static void register() {
        if (registered) {
            return;
        }

        registered = true;
        BlockHoleRenderPipelines.initialize();
        BlockEntityRenderers.register(
                BlockHoleBlockEntities.BLOCK_HOLE_BLOCK_ENTITY,
                context -> new BlockHoleBlockEntityRenderer()
        );
    }
}
