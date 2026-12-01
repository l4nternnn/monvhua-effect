package com.kuilunfuzhe.monvhua.features.hold_hands;

import com.kuilunfuzhe.monvhua.mixin.PlayerEntityRenderStateAccessor;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.resources.PlayerSkin;

public final class HoldHandsSkeletalArmRenderer {
    private static boolean hiddenArm;
    private static boolean hiddenArmVisible;
    private static boolean hiddenSleeveVisible;
    private static HoldHandsSkeletalPose.HandSide hiddenSide;

    private HoldHandsSkeletalArmRenderer() {
    }

    public static void hideVanillaArm(PlayerRenderState state, PlayerModel model) {
        if (hiddenArm || state == null || model == null || !HoldHandsClientState.isHoldingHands(state.id)) {
            return;
        }

        hiddenSide = HoldHandsClientState.getHandSide(state.id);
        hiddenArm = true;
        if (hiddenSide == HoldHandsSkeletalPose.HandSide.LEFT) {
            hiddenArmVisible = model.leftArm.visible;
            hiddenSleeveVisible = model.leftSleeve.visible;
            model.leftArm.visible = false;
            model.leftSleeve.visible = false;
        } else {
            hiddenArmVisible = model.rightArm.visible;
            hiddenSleeveVisible = model.rightSleeve.visible;
            model.rightArm.visible = false;
            model.rightSleeve.visible = false;
        }
    }

    public static void renderHeldArmAndRestore(PlayerRenderState state, PlayerModel model,
                                               PoseStack matrices, MultiBufferSource vertexConsumers, int light) {
        try {
            renderHeldArm(state, matrices, vertexConsumers, light);
        } finally {
            restoreVanillaArm(model);
        }
    }

    public static void restoreVanillaArm(PlayerModel model) {
        if (!hiddenArm || model == null) {
            return;
        }

        if (hiddenSide == HoldHandsSkeletalPose.HandSide.LEFT) {
            model.leftArm.visible = hiddenArmVisible;
            model.leftSleeve.visible = hiddenSleeveVisible;
        } else {
            model.rightArm.visible = hiddenArmVisible;
            model.rightSleeve.visible = hiddenSleeveVisible;
        }
        hiddenArm = false;
        hiddenSide = null;
    }

    public static boolean renderHeldArm(PlayerRenderState state, PoseStack matrices,
                                        MultiBufferSource vertexConsumers, int light) {
        if (state == null || !HoldHandsClientState.isHoldingHands(state.id)) {
            return false;
        }

        PlayerSkin skinTextures = ((PlayerEntityRenderStateAccessor) state).getSkinTextures();
        if (skinTextures == null) {
            return false;
        }

        HoldHandsSkeletalPose.HandSide side = HoldHandsClientState.getHandSide(state.id);
        return HoldHandsRigidArmSegmentRenderer.render(state, matrices, vertexConsumers, skinTextures.texture(), light,
                skinTextures.model() == PlayerSkin.Model.SLIM, side);
    }

}
