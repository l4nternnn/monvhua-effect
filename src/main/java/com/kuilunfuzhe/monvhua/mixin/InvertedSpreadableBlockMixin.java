package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.InvertedBlockContext;
import com.kuilunfuzhe.monvhua.features.gravity.InvertedSupportWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.SpreadingSnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpreadingSnowyDirtBlock.class)
public abstract class InvertedSpreadableBlockMixin {

    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void monvhua$invertedRandomTick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!InvertedBlockContext.shouldMirror(world, pos)) {
            return;
        }

        if (canSurviveInverted(state, world, pos)) {
            if (world.getMaxLocalRawBrightness(invertedSurfacePos(pos)) >= 9) {
                BlockState defaultState = ((SpreadingSnowyDirtBlock) (Object) this).defaultBlockState();
                for (int i = 0; i < 4; i++) {
                    BlockPos targetPos = pos.offset(
                            random.nextInt(3) - 1,
                            random.nextInt(5) - 1,
                            random.nextInt(3) - 1
                    );
                    BlockState targetState = world.getBlockState(targetPos);
                    if (targetState.is(Blocks.DIRT) && canSpreadInverted(defaultState, world, targetPos)) {
                        world.setBlockAndUpdate(targetPos, defaultState.setValue(
                                SnowyDirtBlock.SNOWY,
                                isSnowInverted(world.getBlockState(invertedSurfacePos(targetPos)))
                        ));
                    }
                }
            }
        } else {
            world.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
        }

        ci.cancel();
    }

    private static boolean canSurviveInverted(BlockState state, ServerLevel world, BlockPos pos) {
        BlockPos surfacePos = invertedSurfacePos(pos);
        BlockState surfaceState = world.getBlockState(surfacePos);
        if (surfaceState.is(Blocks.SNOW) && surfaceState.hasProperty(SnowLayerBlock.LAYERS) && surfaceState.getValue(SnowLayerBlock.LAYERS) == 1) {
            return true;
        }
        if (surfaceState.getFluidState().getAmount() == 8) {
            return false;
        }
        return LightEngine.getLightBlockInto(
                state,
                surfaceState,
                InvertedSupportWorldView.flipVertical(Direction.UP),
                surfaceState.getLightBlock()
        ) < 15;
    }

    private static boolean canSpreadInverted(BlockState state, ServerLevel world, BlockPos pos) {
        return canSurviveInverted(state, world, pos) && !world.getFluidState(invertedSurfacePos(pos)).is(FluidTags.WATER);
    }

    private static boolean isSnowInverted(BlockState state) {
        return state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK);
    }

    private static BlockPos invertedSurfacePos(BlockPos pos) {
        return InvertedSupportWorldView.offsetFromFlippedSurface(pos, Direction.UP);
    }
}
