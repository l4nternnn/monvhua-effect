package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionManager;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerChunkCache.class)
public abstract class PossessionEntitySyncMixin {
    @Shadow @Final private ServerLevel level;

    @Inject(method = "broadcastAndSend", at = @At("HEAD"))
    private void monvhua$syncObservedEntity(Entity entity, Packet<?> packet, CallbackInfo ci) {
        PossessionManager.syncObservedEntityPacket(level, entity, packet);
    }

    @Inject(method = "broadcast", at = @At("HEAD"))
    private void monvhua$syncObservedEntityExceptSource(Entity entity, Packet<?> packet, CallbackInfo ci) {
        PossessionManager.syncObservedEntityPacket(level, entity, packet);
    }
}
