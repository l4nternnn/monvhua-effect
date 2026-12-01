package com.kuilunfuzhe.monvhua.mixin.gravity;

import com.google.common.collect.ImmutableList;
import com.kuilunfuzhe.monvhua.features.gravity.GravityClient;
import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityClientEngine;
import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityCollision;
import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityEngine;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.HitboxRenderState;
import net.minecraft.client.renderer.entity.state.HitboxesRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class GravityLivingEntityRendererMixin {
    @Unique
    private boolean monvhua$surfaceGravityTransformActive;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("RETURN"))
    private void monvhua$flipInvertedAreaEntity(LivingEntity entity, LivingEntityRenderState state, float tickDelta, CallbackInfo ci) {
        if (GravityClient.isEntityInInvertedField(entity)) {
            state.isUpsideDown = true;
            state.xRot = -state.xRot;
            state.yRot = -state.yRot;
        }
        monvhua$updateSurfaceGravityHeadAngles(entity, state, tickDelta);
        monvhua$updateSurfaceGravityHitbox(entity, state, tickDelta);
    }

    @Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", shift = At.Shift.BEFORE),
            require = 0)
    private void monvhua$applySurfaceGravityModelTransform(LivingEntityRenderState state, PoseStack matrices, MultiBufferSource vertexConsumers, int light, CallbackInfo ci) {
        if (!(state instanceof PlayerRenderState playerState)) {
            return;
        }
        Entity entity = monvhua$getRenderedEntity(playerState.id);
        if (!SurfaceGravityClientEngine.isRenderActive(entity)) {
            return;
        }
        matrices.pushPose();
        matrices.mulPose(SurfaceGravityClientEngine.modelRotation(entity));
        monvhua$surfaceGravityTransformActive = true;
    }

    @Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"),
            require = 0)
    private void monvhua$restoreSurfaceGravityModelTransform(LivingEntityRenderState state, PoseStack matrices, MultiBufferSource vertexConsumers, int light, CallbackInfo ci) {
        if (!monvhua$surfaceGravityTransformActive) {
            return;
        }
        matrices.popPose();
        monvhua$surfaceGravityTransformActive = false;
    }

    @Unique
    private static Entity monvhua$getRenderedEntity(int entityId) {
        Minecraft client = Minecraft.getInstance();
        return client.level == null ? null : client.level.getEntity(entityId);
    }

    @Unique
    private static void monvhua$updateSurfaceGravityHitbox(Entity entity, LivingEntityRenderState state, float tickDelta) {
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (downDirection == null || downDirection == Direction.DOWN || state.hitboxesRenderState == null) {
            return;
        }
        Vec3 anchor = SurfaceGravityCollision.anchorFromBox(downDirection, entity.getBoundingBox());
        Vec3 origin = new Vec3(state.x, state.y, state.z);
        AABB box = entity.getBoundingBox().move(origin.subtract(anchor));
        Vec3 look = GravityMagic.getSurfaceLook(entity);
        HitboxRenderState hitbox = new HitboxRenderState(
                box.minX - state.x,
                box.minY - state.y,
                box.minZ - state.z,
                box.maxX - state.x,
                box.maxY - state.y,
                box.maxZ - state.z,
                1.0F,
                1.0F,
                1.0F
        );
        state.hitboxesRenderState = new HitboxesRenderState(look.x, look.y, look.z, ImmutableList.of(hitbox));
    }

    @Unique
    private static void monvhua$updateSurfaceGravityHeadAngles(
            Entity entity,
            LivingEntityRenderState state,
            float tickDelta
    ) {
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        SurfaceGravityEngine.SurfaceState surfaceState = GravityMagic.getSurfaceState(entity);
        if (downDirection == null || downDirection == Direction.DOWN || surfaceState == null) {
            return;
        }

        float bodyYaw = Mth.rotLerp(
                tickDelta,
                surfaceState.lastLocalBodyYaw(),
                surfaceState.localBodyYaw()
        );
        state.bodyRot = bodyYaw + monvhua$surfaceRenderYawOffset(downDirection);
        state.yRot = Mth.wrapDegrees(surfaceState.localYaw() - bodyYaw);
        state.xRot = surfaceState.localPitch();
        if (state instanceof HumanoidRenderState bipedState) {
            bipedState.swimAmount = 0.0F;
        }
        if (state instanceof PlayerRenderState playerState) {
            playerState.shouldApplyFlyingYRot = false;
            playerState.flyingYRot = 0.0F;
        }
    }

    @Unique
    private static float monvhua$surfaceRenderYawOffset(Direction downDirection) {
        return 0.0F;
    }
}
