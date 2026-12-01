package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerChunkCache.class)
public abstract class PossessionBlockEntitySyncMixin {
    @Shadow @Final private ServerLevel level;

    @Inject(method = "blockChanged(Lnet/minecraft/core/BlockPos;)V", at = @At("TAIL"))
    private void monvhua$syncObservedBlockEntity(BlockPos pos, CallbackInfo ci) {
        PossessionManager.syncObservedBlock(level, pos);
    }
}
