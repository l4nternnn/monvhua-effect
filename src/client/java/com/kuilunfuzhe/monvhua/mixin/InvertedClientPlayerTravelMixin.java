package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class InvertedClientPlayerTravelMixin {
    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Vec3 monvhua$correctInvertedFlyingMovementInput(Vec3 movementInput) {
        Minecraft client = Minecraft.getInstance();
        Entity entity = (Entity) (Object) this;
        if (client.player != entity) {
            return movementInput;
        }
        return GravityMagic.correctInvertedFlyingMovementInput(entity, movementInput);
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void monvhua$runClientInvertedTravel(Vec3 movementInput, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        Entity entity = (Entity) (Object) this;
        if (client.player != entity) {
            return;
        }

        if (GravityMagic.tickInvertedPlayer(entity, client.player.input.keyPresses)) {
            ci.cancel();
        }
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void monvhua$cancelSurfaceGravityVanillaClientJump(CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        Entity entity = (Entity) (Object) this;
        if (client.player != entity || !GravityMagic.hasNonNormalSurfaceGravity(entity)) {
            return;
        }
        if (entity.isInWater() || entity.isInLava() || entity.isPassenger()) {
            return;
        }
        ci.cancel();
    }
}
