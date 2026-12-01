package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.InvertedBlockContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FarmBlock.class)
public abstract class InvertedFarmlandBlockMixin {

    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
    private void monvhua$invertedCanPlaceAt(BlockState state, LevelReader world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!InvertedBlockContext.shouldMirror(world, pos)) {
            return;
        }

        BlockState stateBelow = world.getBlockState(pos.below());
        if (!stateBelow.isSolid()
                || stateBelow.getBlock() instanceof FenceGateBlock
                || stateBelow.getBlock() instanceof MovingPistonBlock) {
            cir.setReturnValue(true);
        } else {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void monvhua$invertedRandomTick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!InvertedBlockContext.shouldMirror(world, pos)) {
            return;
        }

        int moisture = state.getValue(FarmBlock.MOISTURE);

        if (monvhua$isWaterNearby(world, pos) || world.isRainingAt(pos.above())) {
            if (moisture < 7) {
                world.setBlock(pos, state.setValue(FarmBlock.MOISTURE, 7), 2);
            }
        } else {
            if (moisture > 0) {
                world.setBlock(pos, state.setValue(FarmBlock.MOISTURE, moisture - 1), 2);
            } else if (!monvhua$hasCropInverted(world, pos)) {
                FarmBlock.turnToDirt(null, state, world, pos);
            }
        }

        ci.cancel();
    }

    @Unique
    private static boolean monvhua$hasCropInverted(BlockGetter world, BlockPos pos) {
        return world.getBlockState(pos.below()).is(BlockTags.MAINTAINS_FARMLAND);
    }

    @Unique
    private static boolean monvhua$isWaterNearby(LevelReader world, BlockPos pos) {
        for (BlockPos nearbyPos : BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 1, 4))) {
            if (world.getFluidState(nearbyPos).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }
}
