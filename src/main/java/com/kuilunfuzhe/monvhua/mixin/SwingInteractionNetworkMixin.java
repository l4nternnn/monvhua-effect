package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.swing.SwingEntity;
import com.kuilunfuzhe.monvhua.features.swing.SwingSpatialIndex;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Validates a long swing against the actual seat hit instead of only its pivot entity. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SwingInteractionNetworkMixin {
    @Unique private SwingEntity monvhua$interactedSwing;

    @Inject(method = "noBlocksAround", at = @At("RETURN"), cancellable = true)
    private void monvhua$recognizeSwingSupport(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        AABB body = entity.getBoundingBox();
        AABB feet = new AABB(body.minX, body.minY - .55, body.minZ, body.maxX, body.minY + .0625, body.maxZ);
        for (SwingEntity swing : SwingSpatialIndex.find(entity.level(), feet)) {
            if (!swing.ignoresCollision(entity) && !swing.worldCollisionShapes(feet).isEmpty()) {
                cir.setReturnValue(false);
                return;
            }
        }
    }

    @Redirect(
            method = "handleInteract",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;")
    )
    private AABB monvhua$captureInteractedSwing(Entity entity) {
        monvhua$interactedSwing = entity instanceof SwingEntity swing ? swing : null;
        return entity.getBoundingBox();
    }

    @Redirect(
            method = "handleInteract",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;canInteractWithEntity(Lnet/minecraft/world/phys/AABB;D)Z")
    )
    private boolean monvhua$allowLongSwingSeatInteraction(ServerPlayer player, AABB bounds,
                                                           double extraRange) {
        return monvhua$interactedSwing != null ? monvhua$interactedSwing.canPlayerReachStructure(player)
                : player.canInteractWithEntity(bounds, extraRange);
    }
}
