package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class InvertedPlayerTravelMixin {
    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Vec3 monvhua$correctInvertedFlyingMovementInput(Vec3 movementInput) {
        Entity entity = (Entity) (Object) this;
        if (entity.level().isClientSide()) {
            return movementInput;
        }
        return GravityMagic.correctInvertedFlyingMovementInput(entity, movementInput);
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void monvhua$cancelVanillaTravelInInvertedArea(Vec3 movementInput, CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        if (entity.level().isClientSide()) {
            return;
        }

        if (entity instanceof ServerPlayer player && GravityMagic.tickInvertedPlayer(player, player.getLastClientInput())) {
            ci.cancel();
            return;
        }

        if (GravityMagic.cancelServerInvertedTravel(entity)) {
            ci.cancel();
        }
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void monvhua$cancelSurfaceGravityVanillaJump(CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        if (!GravityMagic.hasNonNormalSurfaceGravity(entity)) {
            return;
        }
        if (entity.isInWater() || entity.isInLava() || entity.isPassenger()) {
            return;
        }
        ci.cancel();
    }
}
