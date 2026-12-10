package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.evil_eyes.server.WallEyeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ChunkMap.class)
public abstract class WallEyeChunkTrackingMixin {
    @Redirect(method = "updateChunkTracking", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;chunkPosition()Lnet/minecraft/world/level/ChunkPos;"))
    private ChunkPos monvhua$wallEyeChunkCenter(ServerPlayer player) {
        Vec3 camera = WallEyeManager.trackingPosition(player);
        return camera == null ? player.chunkPosition() : new ChunkPos(BlockPos.containing(camera));
    }

    @ModifyVariable(method = "updateChunkTracking", at = @At("STORE"), index = 3)
    private int monvhua$wallEyeChunkRadius(int radius, ServerPlayer player) {
        return WallEyeManager.trackingPosition(player) == null ? radius : Math.min(radius, WallEyeManager.WATCH_CHUNK_RADIUS);
    }
}
