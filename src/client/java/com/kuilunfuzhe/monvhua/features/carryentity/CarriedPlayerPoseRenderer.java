package com.kuilunfuzhe.monvhua.features.carryentity;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.item.ItemStack;

public final class CarriedPlayerPoseRenderer {
	private CarriedPlayerPoseRenderer() {
	}

	public static boolean render(EntityRenderDispatcher dispatcher, Entity carried, float tickProgress, MatrixStack matrices,
			VertexConsumerProvider vertexConsumers, int light, boolean hideHead) {
		if (!(carried instanceof AbstractClientPlayerEntity player) || CarryPoseClientState.isDragCarried(player.getId())
				|| !(dispatcher.getRenderer(player) instanceof PlayerEntityRenderer renderer)) {
			return false;
		}

		// Extract the real skin and equipment state so vanilla and modded render layers can participate.
		PlayerEntityRenderState state = renderer.createRenderState();
		renderer.updateRenderState(player, state, tickProgress);
		// The attachment matrix supplies the pose. Suppress vanilla whole-body rotations and label rendering.
		state.pose = EntityPose.STANDING;
		state.isInSneakingPose = false;
		state.handSwingProgress = 0.0F;
		state.isUsingItem = false;
		state.isGliding = false;
		state.leaningPitch = 0.0F;
		state.usingRiptide = false;
		state.deathTime = 0.0F;
		state.shaking = false;
		state.flipUpsideDown = false;
		state.displayName = null;
		state.leashDatas = null;
		if (hideHead) {
			state.hatVisible = false;
			state.equippedHeadStack = ItemStack.EMPTY;
			state.headItemRenderState.clear();
			state.wearingSkullType = null;
			state.wearingSkullProfile = null;
		}

		// Render the features without a second world-space hitbox, shadow or position offset.
		renderer.render(state, matrices, vertexConsumers, light);
		return true;
	}
}
