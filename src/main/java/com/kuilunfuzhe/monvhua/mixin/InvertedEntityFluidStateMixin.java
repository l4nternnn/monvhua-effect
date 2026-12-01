package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class InvertedEntityFluidStateMixin {
    @Shadow
    protected Object2DoubleMap<TagKey<Fluid>> fluidHeight;

    @Shadow
    public abstract Level level();

    @Shadow
    public abstract AABB getBoundingBox();

    @Shadow
    public abstract boolean touchingUnloadedChunk();

    @Shadow
    public abstract boolean isPushedByFluid();

    @Shadow
    public abstract Vec3 getDeltaMovement();

    @Shadow
    public abstract void setDeltaMovement(Vec3 velocity);

    @Shadow
    public abstract boolean isSwimming();

    @Shadow
    public abstract boolean isSprinting();

    @Shadow
    public abstract boolean isPassenger();

    @Shadow
    public abstract void setSwimming(boolean swimming);

    @Inject(method = "updateFluidHeightAndDoFluidPushing", at = @At("HEAD"), cancellable = true)
    private void monvhua$updateInvertedMovementInFluid(TagKey<Fluid> tag, double speed, CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        if (!GravityMagic.isInInvertedArea(entity)) {
            return;
        }

        if (this.touchingUnloadedChunk()) {
            cir.setReturnValue(false);
            return;
        }

        AABB box = this.getBoundingBox().deflate(0.001D);
        int minX = Mth.floor(box.minX);
        int maxX = Mth.ceil(box.maxX);
        int minY = Mth.floor(box.minY);
        int maxY = Mth.ceil(box.maxY);
        int minZ = Mth.floor(box.minZ);
        int maxZ = Mth.ceil(box.maxZ);

        double fluidDepth = 0.0D;
        boolean touching = false;
        boolean pushedByFluids = this.isPushedByFluid();
        Vec3 flow = Vec3.ZERO;
        int flowSamples = 0;
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();

        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    mutable.set(x, y, z);
                    FluidState state = this.level().getFluidState(mutable);
                    if (!state.is(tag)) {
                        continue;
                    }

                    double height = Math.clamp(state.getHeight(this.level(), mutable), 0.0F, 1.0F);
                    double fluidTop = y + 1.0D;
                    double fluidBottom = fluidTop - height;
                    if (fluidTop < box.minY || fluidBottom > box.maxY) {
                        continue;
                    }

                    touching = true;
                    fluidDepth = Math.max(fluidDepth, box.maxY - fluidBottom);
                    if (!pushedByFluids) {
                        continue;
                    }

                    Vec3 velocity = state.getFlow(this.level(), mutable);
                    if (fluidDepth < 0.4D) {
                        velocity = velocity.scale(fluidDepth);
                    }
                    flow = flow.add(velocity);
                    flowSamples++;
                }
            }
        }

        if (flow.length() > 0.0D) {
            if (flowSamples > 0) {
                flow = flow.scale(1.0D / flowSamples);
            }
            if (!(((Object) this) instanceof net.minecraft.world.entity.player.Player)) {
                flow = flow.normalize();
            }

            Vec3 current = this.getDeltaMovement();
            flow = flow.scale(speed);
            if (Math.abs(current.x) < 0.003D
                    && Math.abs(current.z) < 0.003D
                    && flow.length() < 0.0045000000000000005D) {
                flow = flow.normalize().scale(0.0045000000000000005D);
            }
            this.setDeltaMovement(this.getDeltaMovement().add(flow));
        }

        this.fluidHeight.put(tag, fluidDepth);
        cir.setReturnValue(touching);
    }

    @Inject(method = "updateSwimming", at = @At("HEAD"), cancellable = true)
    private void monvhua$updateInvertedSwimming(CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        if (!GravityMagic.isInInvertedArea(entity)) {
            return;
        }

        this.setSwimming(this.isSprinting() && monvhua$isInvertedSubmergedInWater(boxForSwimming(entity)) && !this.isPassenger());
        ci.cancel();
    }

    private boolean monvhua$isInvertedSubmergedInWater(AABB box) {
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        int minX = Mth.floor(box.minX + 0.001D);
        int maxX = Mth.ceil(box.maxX - 0.001D);
        int minY = Mth.floor(box.minY + 0.001D);
        int maxY = Mth.ceil(box.maxY - 0.001D);
        int minZ = Mth.floor(box.minZ + 0.001D);
        int maxZ = Mth.ceil(box.maxZ - 0.001D);

        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    mutable.set(x, y, z);
                    FluidState state = this.level().getFluidState(mutable);
                    if (!state.is(FluidTags.WATER)) {
                        continue;
                    }

                    double height = Math.clamp(state.getHeight(this.level(), mutable), 0.0F, 1.0F);
                    double fluidTop = y + 1.0D;
                    double fluidBottom = fluidTop - height;
                    if (fluidTop >= box.maxY && fluidBottom <= box.minY) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static AABB boxForSwimming(Entity entity) {
        AABB box = entity.getBoundingBox();
        double insetX = Math.min(0.05D, Math.max(0.0D, (box.maxX - box.minX) * 0.25D));
        double insetZ = Math.min(0.05D, Math.max(0.0D, (box.maxZ - box.minZ) * 0.25D));
        return new AABB(
                box.minX + insetX,
                box.maxY - 0.4D,
                box.minZ + insetZ,
                box.maxX - insetX,
                box.maxY,
                box.maxZ - insetZ
        );
    }
}
