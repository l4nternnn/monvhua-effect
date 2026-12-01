package com.kuilunfuzhe.monvhua.features.carryentity;

import com.kuilunfuzhe.monvhua.features.bodypose.render.skeletal.BodyPoseSkeletalPreviewRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Set;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.Entity;

public final class CarryDragSkeletalRenderer {
	private static final Set<String> FIRST_PERSON_VISIBLE_PARTS = Set.of("torso", "left_arm", "right_arm", "left_leg", "right_leg");

	private CarryDragSkeletalRenderer() {
	}

	public static boolean renderIfDragCarried(Entity carried, PoseStack matrices, MultiBufferSource vertexConsumers, int light, boolean hideHead) {
		if (!(carried instanceof AbstractClientPlayer player) || !CarryPoseClientState.isDragCarried(carried.getId())) {
			return false;
		}

		PlayerSkin skinTextures = player.getSkin();
		boolean slim = skinTextures.model() == PlayerSkin.Model.SLIM;
		matrices.pushPose();
		try {
			CarryAttachedRenderMath.applyCarriedModelHorizontalTransform(matrices, 1.0F, true);
			if (hideHead) {
				return BodyPoseSkeletalPreviewRenderer.renderDragPose(matrices, vertexConsumers, skinTextures.texture(), light, slim, FIRST_PERSON_VISIBLE_PARTS);
			}
			return BodyPoseSkeletalPreviewRenderer.renderDragPose(matrices, vertexConsumers, skinTextures.texture(), light, slim);
		} finally {
			matrices.popPose();
		}
	}
}
