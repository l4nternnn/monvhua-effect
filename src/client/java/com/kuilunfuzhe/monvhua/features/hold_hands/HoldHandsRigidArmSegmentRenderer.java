package com.kuilunfuzhe.monvhua.features.hold_hands;

import com.kuilunfuzhe.monvhua.features.carryentity.CarryPoseModelApplier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

final class HoldHandsRigidArmSegmentRenderer {
    private static final double MIN_SEGMENT_LENGTH = 0.04D;
    private static final float ARM_PIXEL_LENGTH = 12.0F;
    private static final float VANILLA_ARM_SCALE = 1.0F;
    private static final double MAX_RENDER_ARM_LENGTH = 1.45D;
    private static final double HARD_RENDER_ARM_LENGTH = 2.20D;
    private static final BakedArm DEFAULT_LEFT_ARM = bakeArm(HoldHandsSkeletalPose.HandSide.LEFT, false);
    private static final BakedArm DEFAULT_RIGHT_ARM = bakeArm(HoldHandsSkeletalPose.HandSide.RIGHT, false);
    private static final BakedArm SLIM_LEFT_ARM = bakeArm(HoldHandsSkeletalPose.HandSide.LEFT, true);
    private static final BakedArm SLIM_RIGHT_ARM = bakeArm(HoldHandsSkeletalPose.HandSide.RIGHT, true);
    private static final Map<Long, Quaternionf> LAST_ROTATIONS = new ConcurrentHashMap<>();
    private static final Map<Long, Vec3> LAST_VALID_TARGETS = new ConcurrentHashMap<>();

    private HoldHandsRigidArmSegmentRenderer() {
    }

    static boolean render(PlayerRenderState state, PoseStack matrices,
                          MultiBufferSource vertexConsumers, ResourceLocation texture, int light,
                          boolean slim, HoldHandsSkeletalPose.HandSide side) {
        if (state == null || matrices == null || vertexConsumers == null || texture == null || side == null) {
            return false;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return false;
        }

        Entity self = client.level.getEntity(state.id);
        if (self == null) {
            return false;
        }

        long renderKey = (((long) state.id) << 1) ^ side.ordinal();
        if (!HoldHandsClientState.isHoldingHands(state.id)) {
            LAST_ROTATIONS.remove(renderKey);
            LAST_VALID_TARGETS.remove(renderKey);
            return false;
        }

        float renderBodyYaw = HoldHandsClientState.isFollower(state.id)
                ? HoldHandsClientState.getHoldBodyYaw(state.id, state.bodyRot)
                : state.bodyRot;
        Vec3 renderFeet = new Vec3(state.x, state.y, state.z);
        if (!finiteVec(renderFeet)) {
            renderFeet = self.position();
        }
        Vec3 targetWorld = HoldHandsClientState.getSharedHandPoint(state.id);
        if (targetWorld == null) {
            return false;
        }
        Vec3 startLocal = HoldHandsLinkGeometry.shoulderSocket(side);
        Vec3 endLocal = HoldHandsLinkGeometry.worldVectorToBodyLocal(targetWorld.subtract(renderFeet), renderBodyYaw);
        Vec3 modelStart = toVanillaModelSpace(startLocal);
        Vec3 modelEnd = toVanillaModelSpace(endLocal);
        Vec3 modelSegment = modelEnd.subtract(modelStart);
        double segmentLength = modelSegment.length();
        if (!Double.isFinite(segmentLength) || segmentLength <= MIN_SEGMENT_LENGTH) {
            return false;
        }

        if (segmentLength > MAX_RENDER_ARM_LENGTH) {
            Vec3 previousTarget = LAST_VALID_TARGETS.get(renderKey);
            if (finiteVec(previousTarget)) {
                Vec3 previousLocal = HoldHandsLinkGeometry.worldVectorToBodyLocal(
                        previousTarget.subtract(renderFeet), renderBodyYaw);
                Vec3 previousModel = toVanillaModelSpace(previousLocal);
                if (previousModel.subtract(modelStart).length() <= HARD_RENDER_ARM_LENGTH) {
                    modelEnd = previousModel;
                    modelSegment = modelEnd.subtract(modelStart);
                    segmentLength = modelSegment.length();
                }
            }
            if (segmentLength > MAX_RENDER_ARM_LENGTH) {
                if (segmentLength > HARD_RENDER_ARM_LENGTH) {
                    modelEnd = modelStart.add(modelSegment.scale(MAX_RENDER_ARM_LENGTH / segmentLength));
                    modelSegment = modelEnd.subtract(modelStart);
                }
                segmentLength = modelSegment.length();
            }
        }
        if (!Double.isFinite(segmentLength) || segmentLength <= MIN_SEGMENT_LENGTH
                || segmentLength > HARD_RENDER_ARM_LENGTH) {
            return false;
        }
        Vec3 safeTargetWorld = renderFeet.add(HoldHandsLinkGeometry.bodyLocalToWorldVector(
                fromVanillaModelSpace(modelEnd), renderBodyYaw));
        if (finiteVec(safeTargetWorld)) {
            LAST_VALID_TARGETS.put(renderKey, safeTargetWorld);
        }
        if (LAST_ROTATIONS.size() > 4096 || LAST_VALID_TARGETS.size() > 4096) {
            LAST_ROTATIONS.clear();
            LAST_VALID_TARGETS.clear();
            if (finiteVec(safeTargetWorld)) {
                LAST_VALID_TARGETS.put(renderKey, safeTargetWorld);
            }
        }

        VertexConsumer vertices = vertexConsumers.getBuffer(RenderType.entityCutoutNoCull(texture));
        Quaternionf rotation = smoothRotation(renderKey, stableArmRotation(modelSegment.scale(1.0D / segmentLength), side));
        renderArmModel(matrices, vertices, modelStart, modelEnd,
                bakedArm(side, slim), side, light, rotation);
        return true;
    }

    private static Vec3 toVanillaModelSpace(Vec3 bodyLocal) {
        return new Vec3(-bodyLocal.x, 1.501D - bodyLocal.y, -bodyLocal.z);
    }

    private static Vec3 fromVanillaModelSpace(Vec3 model) {
        return new Vec3(-model.x, 1.501D - model.y, -model.z);
    }

    private static void renderArmModel(PoseStack matrices, VertexConsumer vertices, Vec3 start, Vec3 end,
                                       BakedArm arm, HoldHandsSkeletalPose.HandSide side, int light,
                                       Quaternionf rotation) {
        Vec3 segment = end.subtract(start);
        double length = segment.length();
        if (length <= MIN_SEGMENT_LENGTH) {
            return;
        }

        Vec3 axis = segment.scale(1.0D / length);
        matrices.pushPose();
        try {
            matrices.translate((float) start.x, (float) start.y, (float) start.z);
            matrices.mulPose(rotation);
            matrices.scale(1.0F, VANILLA_ARM_SCALE, 1.0F);
            CarryPoseModelApplier.beginSuppressPartPose();
            try {
                arm.root().render(matrices, vertices, light, OverlayTexture.NO_OVERLAY);
            } finally {
                CarryPoseModelApplier.endSuppressPartPose();
            }
        } finally {
            matrices.popPose();
        }
    }

    private static Quaternionf smoothRotation(long key, Quaternionf target) {
        Quaternionf previous = LAST_ROTATIONS.get(key);
        if (previous == null) {
            Quaternionf stored = new Quaternionf(target);
            LAST_ROTATIONS.put(key, stored);
            return target;
        }
        previous.slerp(target, 0.35F);
        return new Quaternionf(previous);
    }

    private static Quaternionf stableArmRotation(Vec3 armAxis, HoldHandsSkeletalPose.HandSide side) {
        Vec3 direction = safeNormalize(armAxis, new Vec3(0.0D, 1.0D, 0.0D));
        return new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F),
                new Vector3f((float) direction.x, (float) direction.y, (float) direction.z));
    }

    private static Vec3 perpendicularComponent(Vec3 vector, Vec3 normal) {
        return vector.subtract(normal.scale(vector.dot(normal)));
    }

    private static Vec3 safeNormalize(Vec3 vector, Vec3 fallback) {
        return vector.lengthSqr() > 0.000001D ? vector.normalize() : fallback;
    }

    private static boolean finiteVec(Vec3 value) {
        return value != null && Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }

    private static BakedArm bakedArm(HoldHandsSkeletalPose.HandSide side, boolean slim) {
        if (side == HoldHandsSkeletalPose.HandSide.LEFT) {
            return slim ? SLIM_LEFT_ARM : DEFAULT_LEFT_ARM;
        }
        return slim ? SLIM_RIGHT_ARM : DEFAULT_RIGHT_ARM;
    }

    private static BakedArm bakeArm(HoldHandsSkeletalPose.HandSide side, boolean slim) {
        int width = slim ? 3 : 4;
        int skinU = side == HoldHandsSkeletalPose.HandSide.LEFT ? 32 : 40;
        int skinV = side == HoldHandsSkeletalPose.HandSide.LEFT ? 48 : 16;
        int sleeveU = side == HoldHandsSkeletalPose.HandSide.LEFT ? 48 : 40;
        int sleeveV = side == HoldHandsSkeletalPose.HandSide.LEFT ? 48 : 32;
        float minX = -width * 0.5F;

        MeshDefinition modelData = new MeshDefinition();
        PartDefinition root = modelData.getRoot();
        PartDefinition arm = root.addOrReplaceChild("arm",
                CubeListBuilder.create().texOffs(skinU, skinV).addBox(minX, 0.0F, -2.0F,
                        width, ARM_PIXEL_LENGTH, 4.0F),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        arm.addOrReplaceChild("sleeve",
                CubeListBuilder.create().texOffs(sleeveU, sleeveV).addBox(minX, 0.0F, -2.0F,
                        width, ARM_PIXEL_LENGTH, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        return new BakedArm(LayerDefinition.create(modelData, 64, 64).bakeRoot());
    }

    private record BakedArm(ModelPart root) {
    }
}
