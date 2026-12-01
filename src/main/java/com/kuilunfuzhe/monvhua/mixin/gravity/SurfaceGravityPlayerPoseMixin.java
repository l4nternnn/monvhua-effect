package com.kuilunfuzhe.monvhua.mixin.gravity;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityCollision;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class SurfaceGravityPlayerPoseMixin {
    @Inject(method = "canPlayerFitWithinBlocksAndEntitiesWhen", at = @At("HEAD"), cancellable = true)
    private void monvhua$canChangeIntoSurfacePose(Pose pose, CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection == null || downDirection == Direction.DOWN) {
            return;
        }
        if ((pose == Pose.CROUCHING || pose == Pose.SWIMMING)
                && entity.isShiftKeyDown()) {
            cir.setReturnValue(true);
            return;
        }
        Vec3 anchor = SurfaceGravityCollision.anchorFromBox(downDirection, entity.getBoundingBox());
        cir.setReturnValue(entity.level().noCollision(
                entity,
                SurfaceGravityCollision.boxAt(entity, downDirection, anchor, pose).deflate(1.0E-7D)
        ));
    }
}
