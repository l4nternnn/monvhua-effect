package com.kuilunfuzhe.monvhua.features.gravity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class GravityBlockEntityRenderer extends EntityRenderer<GravityBlockEntity, GravityBlockEntityRenderer.GravityBlockRenderState> {
    private static final double FAR_RENDER_DISTANCE_SQUARED = 96.0D * 96.0D;
    private static final double BACKFACE_OCCLUSION_MIN_RADIUS = 2.0D;
    private static final double BACKFACE_OCCLUSION_DOT_BIAS = 0.18D;

    public GravityBlockEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
    }

    @Override
    public GravityBlockRenderState createRenderState() {
        return new GravityBlockRenderState();
    }

    @Override
    public void extractRenderState(GravityBlockEntity entity, GravityBlockRenderState state, float tickDelta) {
        super.extractRenderState(entity, state, tickDelta);
        state.blockState = entity.getBlockState();
        state.pitch = lerp(entity.prevRenderPitch, entity.renderPitch, tickDelta);
        state.yaw = lerp(entity.prevRenderYaw, entity.renderYaw, tickDelta);
        state.roll = lerp(entity.prevRenderRoll, entity.renderRoll, tickDelta);
        state.grouped = entity.hasRenderGroup();
        state.groupCenter = entity.getRenderGroupCenter();
        state.groupRadius = entity.getRenderGroupRadius();
        state.groupOwnerId = entity.getRenderGroupOwnerId();
    }

    @Override
    public void render(GravityBlockRenderState state, PoseStack matrices, MultiBufferSource vertexConsumers, int light) {
        if (shouldSkipBlockGroupRender(state)) {
            return;
        }
        matrices.pushPose();
        matrices.translate(-0.5D, 0.0D, -0.5D);
        matrices.translate(0.5D, 0.5D, 0.5D);
        matrices.mulPose(Axis.XP.rotationDegrees(state.pitch));
        matrices.mulPose(Axis.YP.rotationDegrees(state.yaw));
        matrices.mulPose(Axis.ZP.rotationDegrees(state.roll));
        matrices.translate(-0.5D, -0.5D, -0.5D);
        Minecraft.getInstance().getBlockRenderer()
                .renderSingleBlock(state.blockState, matrices, vertexConsumers, light, OverlayTexture.NO_OVERLAY);
        matrices.popPose();
        super.render(state, matrices, vertexConsumers, light);
    }

    private static float lerp(float start, float end, float delta) {
        return start + (end - start) * delta;
    }

    private static boolean shouldSkipBlockGroupRender(GravityBlockRenderState state) {
        if (!state.grouped) {
            return false;
        }
        if (state.distanceToCameraSq > FAR_RENDER_DISTANCE_SQUARED) {
            return true;
        }
        if (state.groupRadius < BACKFACE_OCCLUSION_MIN_RADIUS) {
            return false;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.gameRenderer == null || client.gameRenderer.getMainCamera() == null) {
            return false;
        }
        Vec3 groupCenter = currentGroupCenter(client, state);
        Vec3 camera = client.gameRenderer.getMainCamera().getPosition();
        Vec3 centerToCamera = camera.subtract(groupCenter);
        double centerDistance = centerToCamera.length();
        if (centerDistance <= state.groupRadius * 1.15D) {
            return false;
        }

        Vec3 centerToBlock = new Vec3(state.x, state.y, state.z).subtract(groupCenter);
        double blockDistance = centerToBlock.length();
        if (blockDistance < 1.0E-4D) {
            return false;
        }
        double facingDot = centerToBlock.dot(centerToCamera) / (blockDistance * centerDistance);
        return facingDot < -BACKFACE_OCCLUSION_DOT_BIAS;
    }

    private static Vec3 currentGroupCenter(Minecraft client, GravityBlockRenderState state) {
        if (state.groupOwnerId >= 0 && client.level != null) {
            Entity owner = client.level.getEntity(state.groupOwnerId);
            if (owner != null) {
                return new Vec3(owner.getX(), owner.getY() + owner.getBbHeight() + 3.0D + Math.max(0.0D, state.groupRadius - 0.75D), owner.getZ());
            }
        }
        return state.groupCenter;
    }

    public static class GravityBlockRenderState extends EntityRenderState {
        public BlockState blockState = Blocks.STONE.defaultBlockState();
        public float pitch;
        public float yaw;
        public float roll;
        public boolean grouped;
        public Vec3 groupCenter = Vec3.ZERO;
        public double groupRadius;
        public int groupOwnerId = -1;
    }
}
