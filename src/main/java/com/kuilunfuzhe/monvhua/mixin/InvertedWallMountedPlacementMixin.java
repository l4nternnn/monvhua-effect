package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FaceAttachedHorizontalDirectionalBlock.class)
public abstract class InvertedWallMountedPlacementMixin {
    @Inject(method = "updateShape", at = @At("HEAD"), cancellable = true)
    private void monvhua$keepInvertedVerticalFaceAttached(BlockState state, LevelReader world, ScheduledTickAccess tickView, BlockPos pos,
                                                          Direction direction, BlockPos neighborPos, BlockState neighborState,
                                                          RandomSource random, CallbackInfoReturnable<BlockState> cir) {
        Direction supportDirection = monvhua$invertedSupportDirection(state, world, pos);
        if (supportDirection == null || direction.getAxis() != Direction.Axis.Y) {
            return;
        }

        boolean hasSupport = FaceAttachedHorizontalDirectionalBlock.canAttach(world, pos, supportDirection);
        if (!hasSupport) {
            cir.setReturnValue(Blocks.AIR.defaultBlockState());
        } else if (direction == supportDirection.getOpposite()) {
            cir.setReturnValue(state);
        }
    }

    private Direction monvhua$invertedSupportDirection(BlockState state, LevelReader world, BlockPos pos) {
        if (!(world instanceof Level realWorld)
                || !state.hasProperty(BlockStateProperties.ATTACH_FACE)
                || !GravityMagic.isInInvertedArea(realWorld.dimension(), pos.getCenter())) {
            return null;
        }

        AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
        if (face == AttachFace.FLOOR) {
            return Direction.UP;
        }
        if (face == AttachFace.CEILING) {
            return Direction.DOWN;
        }
        return null;
    }
}
