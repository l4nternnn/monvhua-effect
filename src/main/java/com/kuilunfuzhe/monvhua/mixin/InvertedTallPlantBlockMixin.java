package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.gravity.InvertedSupportWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DoublePlantBlock.class)
public abstract class InvertedTallPlantBlockMixin {
    @Inject(method = "getStateForPlacement", at = @At("HEAD"), cancellable = true)
    private void monvhua$getInvertedPlacementState(BlockPlaceContext context, CallbackInfoReturnable<BlockState> cir) {
        Level world = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!GravityMagic.isInInvertedArea(world.dimension(), pos.getCenter())
                || pos.getY() <= world.getMinY()
                || !world.getBlockState(pos.below()).canBeReplaced()) {
            return;
        }

        BlockState state = ((DoublePlantBlock) (Object) this).defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER);
        if (state.canSurvive(new InvertedSupportWorldView(world, pos), pos)) {
            cir.setReturnValue(state);
        }
    }

    @Inject(method = "setPlacedBy", at = @At("HEAD"), cancellable = true)
    private void monvhua$placeInvertedUpperHalf(Level world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack itemStack, CallbackInfo ci) {
        if (!monvhua$isInvertedLowerHalf(world, pos, state)) {
            return;
        }

        BlockPos upperPos = pos.below();
        BlockState upperState = ((DoublePlantBlock) (Object) this).defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
        world.setBlock(upperPos, DoublePlantBlock.copyWaterloggedFrom(world, upperPos, upperState), Block.UPDATE_ALL);
        ci.cancel();
    }

    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
    private void monvhua$allowInvertedHalfSupport(BlockState state, LevelReader world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!(world instanceof Level realWorld)
                || !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return;
        }

        DoubleBlockHalf half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
        if (half == DoubleBlockHalf.UPPER) {
            if (monvhua$isMatchingHalf(world, pos.above(), state, DoubleBlockHalf.LOWER)
                    && monvhua$isInInvertedArea(realWorld, pos.above())) {
                cir.setReturnValue(true);
            }
            return;
        }

        if (monvhua$hasNormalCounterpart(world, pos, state) && !monvhua$hasInvertedCounterpart(world, pos, state)) {
            return;
        }

        if (!monvhua$isInInvertedArea(realWorld, pos)) {
            return;
        }

        if (state.canSurvive(new InvertedSupportWorldView(world, pos), pos)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "updateShape", at = @At("HEAD"), cancellable = true)
    private void monvhua$keepInvertedHalvesAttached(BlockState state, LevelReader world, ScheduledTickAccess tickView, BlockPos pos,
                                                    Direction direction, BlockPos neighborPos, BlockState neighborState,
                                                    RandomSource random, CallbackInfoReturnable<BlockState> cir) {
        if (!(world instanceof Level realWorld) || !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return;
        }

        DoubleBlockHalf half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
        boolean hasNormalCounterpart = monvhua$hasNormalCounterpart(world, pos, state);
        boolean hasInvertedCounterpart = monvhua$hasInvertedCounterpart(world, pos, state);
        boolean invertedContext = hasInvertedCounterpart || !hasNormalCounterpart && monvhua$isInInvertedArea(realWorld, pos);
        if (half == DoubleBlockHalf.LOWER) {
            if (direction == Direction.DOWN && invertedContext) {
                cir.setReturnValue(monvhua$isMatchingHalf(world, pos.below(), state, DoubleBlockHalf.UPPER) ? state : Blocks.AIR.defaultBlockState());
            } else if (direction == Direction.UP && invertedContext) {
                cir.setReturnValue(state.canSurvive(world, pos) ? state : Blocks.AIR.defaultBlockState());
            }
            return;
        }

        if (direction == Direction.UP && invertedContext) {
            cir.setReturnValue(monvhua$isMatchingHalf(world, pos.above(), state, DoubleBlockHalf.LOWER) ? state : Blocks.AIR.defaultBlockState());
        } else if (direction == Direction.DOWN && hasInvertedCounterpart) {
            cir.setReturnValue(state);
        }
    }

    @Unique
    private boolean monvhua$isInvertedLowerHalf(Level world, BlockPos pos, BlockState state) {
        return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER
                && GravityMagic.isInInvertedArea(world.dimension(), pos.getCenter())
                && world.getBlockState(pos.below()).canBeReplaced()
                && monvhua$hasInvertedTallPlantSupport(world, pos, state);
    }

    @Unique
    private boolean monvhua$hasInvertedTallPlantSupport(Level world, BlockPos pos, BlockState state) {
        if (!world.getBlockState(pos.above()).canBeReplaced()) {
            return true;
        }
        return state.canSurvive(new InvertedSupportWorldView(world, pos), pos);
    }

    @Unique
    private boolean monvhua$hasNormalCounterpart(LevelReader world, BlockPos pos, BlockState state) {
        DoubleBlockHalf half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
        return half == DoubleBlockHalf.LOWER
                ? monvhua$isMatchingHalf(world, pos.above(), state, DoubleBlockHalf.UPPER)
                : monvhua$isMatchingHalf(world, pos.below(), state, DoubleBlockHalf.LOWER);
    }

    @Unique
    private boolean monvhua$hasInvertedCounterpart(LevelReader world, BlockPos pos, BlockState state) {
        DoubleBlockHalf half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
        return half == DoubleBlockHalf.LOWER
                ? monvhua$isMatchingHalf(world, pos.below(), state, DoubleBlockHalf.UPPER)
                : monvhua$isMatchingHalf(world, pos.above(), state, DoubleBlockHalf.LOWER);
    }

    @Unique
    private boolean monvhua$isInInvertedArea(Level world, BlockPos pos) {
        return GravityMagic.isInInvertedArea(world.dimension(), pos.getCenter());
    }

    @Unique
    private boolean monvhua$isMatchingHalf(LevelReader world, BlockPos pos, BlockState state, DoubleBlockHalf half) {
        BlockState other = world.getBlockState(pos);
        return other.is(state.getBlock())
                && other.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && other.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == half;
    }
}
