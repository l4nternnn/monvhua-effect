package com.kuilunfuzhe.monvhua.features.swing;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A captured block in coordinates relative to the swing pivot. */
public record SwingBlock(BlockPos localPos, BlockState state) {
    public SwingBlock {
        localPos = localPos.immutable();
    }
}
