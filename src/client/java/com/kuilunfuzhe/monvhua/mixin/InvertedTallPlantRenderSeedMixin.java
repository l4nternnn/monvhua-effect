package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.InvertedDoubleBlockRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DoublePlantBlock.class)
public abstract class InvertedTallPlantRenderSeedMixin {
    @Inject(method = "getSeed", at = @At("HEAD"), cancellable = true)
    private void monvhua$useInvertedLowerHalfRenderingSeed(BlockState state, BlockPos pos, CallbackInfoReturnable<Long> cir) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return;
        }

        InvertedDoubleBlockRenderState.prepareModelState(client.level.dimension(), client.level, pos, state);
        if (state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != DoubleBlockHalf.UPPER
                || !InvertedDoubleBlockRenderState.hasInvertedCounterpart(client.level, pos, state)) {
            return;
        }

        BlockPos anchor = pos.above();
        cir.setReturnValue(Mth.getSeed(anchor.getX(), anchor.getY(), anchor.getZ()));
    }
}
