package com.kuilunfuzhe.monvhua.features.gravity;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public final class InvertedBlockContext {
    private InvertedBlockContext() {
    }

    public static boolean shouldMirror(BlockGetter world, BlockPos pos) {
        if (!(world instanceof Level realWorld)) {
            return false;
        }

        return shouldMirror(realWorld.dimension(), world, pos, world.getBlockState(pos));
    }

    public static boolean shouldMirror(ResourceKey<Level> worldKey, BlockGetter blockView, BlockPos pos, BlockState state) {
        if (GravityMagic.isInInvertedArea(worldKey, pos.getCenter())) {
            return true;
        }

        BlockPos counterpart = connectedDoubleBlockPos(blockView, pos, state);
        return counterpart != null && GravityMagic.isInInvertedArea(worldKey, counterpart.getCenter());
    }

    public static BlockPos connectedDoubleBlockPos(BlockGetter world, BlockPos pos, BlockState state) {
        if (!state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return null;
        }

        DoubleBlockHalf half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
        if (half == DoubleBlockHalf.LOWER) {
            BlockPos up = pos.above();
            if (isMatchingHalf(world, up, state, DoubleBlockHalf.UPPER)) {
                return up;
            }

            BlockPos down = pos.below();
            return isMatchingHalf(world, down, state, DoubleBlockHalf.UPPER) ? down : null;
        }

        BlockPos down = pos.below();
        if (isMatchingHalf(world, down, state, DoubleBlockHalf.LOWER)) {
            return down;
        }

        BlockPos up = pos.above();
        return isMatchingHalf(world, up, state, DoubleBlockHalf.LOWER) ? up : null;
    }

    public static boolean isMatchingHalf(BlockGetter world, BlockPos pos, BlockState state, DoubleBlockHalf half) {
        BlockState other = world.getBlockState(pos);
        return other.is(state.getBlock())
                && other.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && other.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == half;
    }
}
