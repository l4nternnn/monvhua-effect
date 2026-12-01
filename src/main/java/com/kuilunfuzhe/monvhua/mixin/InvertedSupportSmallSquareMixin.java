package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.InvertedSupportWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Block.class)
public abstract class InvertedSupportSmallSquareMixin {
    @ModifyVariable(
            method = "canSupportCenter",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private static Direction monvhua$flipInvertedSmallSquareSide(Direction direction, LevelReader world, BlockPos pos) {
        return InvertedSupportWorldView.flipDirection(world, direction);
    }
}
