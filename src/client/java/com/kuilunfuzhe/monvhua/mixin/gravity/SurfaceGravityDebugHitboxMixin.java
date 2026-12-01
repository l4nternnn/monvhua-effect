package com.kuilunfuzhe.monvhua.mixin.gravity;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityCollision;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HitboxesRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
public abstract class SurfaceGravityDebugHitboxMixin {
    @Inject(
            method = "renderHitboxes(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/client/renderer/entity/state/HitboxesRenderState;Lnet/minecraft/client/renderer/MultiBufferSource;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void monvhua$renderSurfaceGravityHitboxes(PoseStack matrices, EntityRenderState state, HitboxesRenderState hitbox, MultiBufferSource vertexConsumers, CallbackInfo ci) {
        Entity entity = monvhua$getEntity(state);
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(entity);
        if (entity == null || downDirection == null || downDirection == Direction.DOWN) {
            return;
        }

        Vec3 anchor = SurfaceGravityCollision.anchorFromBox(downDirection, entity.getBoundingBox());
        Vec3 renderOrigin = new Vec3(state.x, state.y, state.z);
        AABB box = entity.getBoundingBox().move(renderOrigin.subtract(anchor));
        Vec3 eye = SurfaceGravityCollision.eyePosFromBox(entity, downDirection, box);
        Vec3 eyeLocal = eye.subtract(renderOrigin);
        Vec3 look = GravityMagic.getSurfaceLook(entity);

        VertexConsumer vertices = vertexConsumers.getBuffer(RenderType.lines());
        ShapeRenderer.renderLineBox(
                matrices,
                vertices,
                box.minX - state.x,
                box.minY - state.y,
                box.minZ - state.z,
                box.maxX - state.x,
                box.maxY - state.y,
                box.maxZ - state.z,
                1.0F,
                1.0F,
                1.0F,
                1.0F
        );
        ShapeRenderer.renderVector(
                matrices,
                vertices,
                new Vector3f((float) eyeLocal.x, (float) eyeLocal.y, (float) eyeLocal.z),
                look.scale(3.0D),
                -16776961
        );
        ci.cancel();
    }

    @Unique
    private static Entity monvhua$getEntity(EntityRenderState state) {
        if (!(state instanceof PlayerRenderState playerState)) {
            return null;
        }
        Minecraft client = Minecraft.getInstance();
        return client.level == null ? null : client.level.getEntity(playerState.id);
    }
}
