package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.evil_eyes.server.WallEyeManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
public abstract class WallEyeEntityTrackingMixin {
    @Redirect(method = "updatePlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;position()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 monvhua$wallEyeTrackingPosition(ServerPlayer player) {
        Vec3 camera = WallEyeManager.trackingPosition(player);
        return camera == null ? player.position() : camera;
    }
}
