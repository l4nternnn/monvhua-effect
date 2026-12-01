package com.kuilunfuzhe.monvhua.features.gravity;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public final class InvertedDoubleBlockRenderState {
    private static final ThreadLocal<ModelState> MODEL_STATE = new ThreadLocal<>();

    private InvertedDoubleBlockRenderState() {
    }

    public static void prepareModelState(ResourceKey<Level> worldKey, BlockGetter world, BlockPos pos, BlockState state) {
        BlockState replacement = replacementState(worldKey, world, pos, state);
        if (replacement == state) {
            MODEL_STATE.remove();
            return;
        }
        MODEL_STATE.set(new ModelState(state, replacement));
    }

    public static BlockState consumeModelState(BlockState requested) {
        ModelState modelState = MODEL_STATE.get();
        MODEL_STATE.remove();
        if (modelState == null || modelState.original != requested) {
            return requested;
        }
        return modelState.replacement;
    }

    public static BlockState replacementState(ResourceKey<Level> worldKey, BlockGetter world, BlockPos pos, BlockState state) {
        if (!state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || !(state.getBlock() instanceof DoublePlantBlock)
                || !InvertedBlockContext.shouldMirror(worldKey, world, pos, state)
                || hasInvertedCounterpart(world, pos, state)
                || !hasNormalCounterpart(world, pos, state)) {
            return state;
        }

        DoubleBlockHalf half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
        return state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, half == DoubleBlockHalf.LOWER ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
    }

    public static boolean hasNormalCounterpart(BlockGetter world, BlockPos pos, BlockState state) {
        if (!state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return false;
        }

        DoubleBlockHalf half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
        return half == DoubleBlockHalf.LOWER
                ? InvertedBlockContext.isMatchingHalf(world, pos.above(), state, DoubleBlockHalf.UPPER)
                : InvertedBlockContext.isMatchingHalf(world, pos.below(), state, DoubleBlockHalf.LOWER);
    }

    public static boolean hasInvertedCounterpart(BlockGetter world, BlockPos pos, BlockState state) {
        if (!state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return false;
        }

        DoubleBlockHalf half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
        return half == DoubleBlockHalf.LOWER
                ? InvertedBlockContext.isMatchingHalf(world, pos.below(), state, DoubleBlockHalf.UPPER)
                : InvertedBlockContext.isMatchingHalf(world, pos.above(), state, DoubleBlockHalf.LOWER);
    }

    private record ModelState(BlockState original, BlockState replacement) {
    }
}
