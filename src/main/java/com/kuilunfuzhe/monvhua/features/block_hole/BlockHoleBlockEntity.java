package com.kuilunfuzhe.monvhua.features.block_hole;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class BlockHoleBlockEntity extends BlockEntity {
    public BlockHoleBlockEntity(BlockPos pos, BlockState state) {
        super(BlockHoleBlockEntities.BLOCK_HOLE_BLOCK_ENTITY, pos, state);
    }
}
