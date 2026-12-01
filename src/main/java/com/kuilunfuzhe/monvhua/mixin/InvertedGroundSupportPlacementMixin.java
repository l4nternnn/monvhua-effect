package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.InvertedBlockContext;
import com.kuilunfuzhe.monvhua.features.gravity.InvertedSupportWorldView;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class InvertedGroundSupportPlacementMixin {
    @Unique
    private static final ThreadLocal<Boolean> MONVHUA_CHECKING_INVERTED_SUPPORT = ThreadLocal.withInitial(() -> false);

    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
    private void monvhua$useInvertedSupportSurface(LevelReader world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (world instanceof InvertedSupportWorldView
                || MONVHUA_CHECKING_INVERTED_SUPPORT.get()
                || !InvertedBlockContext.shouldMirror(world, pos)) {
            return;
        }

        MONVHUA_CHECKING_INVERTED_SUPPORT.set(true);
        try {
            BlockState state = (BlockState) (Object) this;
            if (state.getBlock() instanceof DoublePlantBlock) {
                return;
            }
            cir.setReturnValue(state.canSurvive(new InvertedSupportWorldView(world, pos), pos));
        } finally {
            MONVHUA_CHECKING_INVERTED_SUPPORT.set(false);
        }
    }
}
