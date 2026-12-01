package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.InvertedDoubleBlockRenderState;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockRenderDispatcher.class)
public abstract class InvertedBlockRenderManagerMixin {
    @Shadow
    @Final
    private BlockModelShaper blockModelShaper;

    @Inject(method = "getBlockModel", at = @At("HEAD"), cancellable = true)
    private void monvhua$useInvertedDoubleBlockModel(BlockState state, CallbackInfoReturnable<BlockStateModel> cir) {
        BlockState replacement = InvertedDoubleBlockRenderState.consumeModelState(state);
        if (replacement != state) {
            cir.setReturnValue(blockModelShaper.getBlockModel(replacement));
        }
    }
}
