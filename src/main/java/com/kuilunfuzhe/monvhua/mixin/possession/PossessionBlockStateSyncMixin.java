package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class PossessionBlockStateSyncMixin {
    @Inject(method = "sendBlockUpdated", at = @At("TAIL"))
    private void monvhua$syncObservedBlockState(BlockPos pos, BlockState oldState, BlockState newState,
                                                int flags, CallbackInfo ci) {
        PossessionManager.syncObservedBlock((ServerLevel) (Object) this, pos);
    }
}
