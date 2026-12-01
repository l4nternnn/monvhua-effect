package com.kuilunfuzhe.monvhua.mixin.gravity;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityBasis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public abstract class SurfaceGravityPlayerRenderOffsetMixin {
    @Inject(method = "getRenderOffset(Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("RETURN"), cancellable = true)
    private void monvhua$surfaceSneakRenderOffset(PlayerRenderState state, CallbackInfoReturnable<Vec3> cir) {
        Minecraft client = Minecraft.getInstance();
        Entity entity = client.level == null ? null : client.level.getEntity(state.id);
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection == null || downDirection == Direction.DOWN) {
            return;
        }
        float crouchProgress = GravityMagic.getSurfaceCrouchProgress(entity, 1.0F);
        if (!state.isCrouching && crouchProgress <= 1.0E-4F) {
            return;
        }

        double vanillaSneakOffset = -2.0D * state.scale / 16.0D;
        Vec3 originalOffset = cir.getReturnValue();
        Vec3 withoutVanillaSneakOffset = state.isCrouching
                ? originalOffset.subtract(0.0D, vanillaSneakOffset, 0.0D)
                : originalOffset;
        Vec3 surfaceSneakOffset = SurfaceGravityBasis.directionVector(downDirection).scale(-vanillaSneakOffset * crouchProgress);
        cir.setReturnValue(withoutVanillaSneakOffset.add(surfaceSneakOffset));
    }
}
