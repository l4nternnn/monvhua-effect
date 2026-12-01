package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.InvertedSupportWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class InvertedSupportSideShapeMixin {
    @ModifyVariable(
            method = "isFaceSturdy(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/SupportType;)Z",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private Direction monvhua$flipInvertedSupportSide(Direction direction, BlockGetter world, BlockPos pos) {
        return InvertedSupportWorldView.flipDirection(world, direction);
    }
}
