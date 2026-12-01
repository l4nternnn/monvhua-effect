package com.kuilunfuzhe.monvhua.features.block.body_skeletal;

import com.kuilunfuzhe.monvhua.entity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class SkeletalHeadBlockEntity extends SkeletalBodyPartBlockEntity {
    public SkeletalHeadBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SKELETAL_HEAD_BLOCK_ENTITY, pos, state, SkeletalBodyPart.HEAD);
    }
}
