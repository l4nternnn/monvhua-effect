package com.kuilunfuzhe.monvhua.features.carryentity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;

public final class CarriedPlayerPoseRenderer {
	private CarriedPlayerPoseRenderer() {
	}

	public static boolean render(EntityRenderDispatcher dispatcher, Entity carried, float tickProgress, PoseStack matrices,
			MultiBufferSource vertexConsumers, int light, boolean hideHead) {
		if (!(carried instanceof AbstractClientPlayer player) || CarryPoseClientState.isDragCarried(player.getId())
				|| !(dispatcher.getRenderer(player) instanceof PlayerRenderer renderer)) {
			return false;
		}

		// Extract the real skin and equipment state so vanilla and modded render layers can participate.
		PlayerRenderState state = renderer.createRenderState();
		renderer.extractRenderState(player, state, tickProgress);
		// The attachment matrix supplies the pose. Suppress vanilla whole-body rotations and label rendering.
		state.pose = Pose.STANDING;
		state.isCrouching = false;
		state.attackTime = 0.0F;
		state.isUsingItem = false;
		state.isFallFlying = false;
		state.swimAmount = 0.0F;
		state.isAutoSpinAttack = false;
		state.deathTime = 0.0F;
		state.isFullyFrozen = false;
		state.isUpsideDown = false;
		state.nameTag = null;
		state.leashStates = null;
		if (hideHead) {
			state.showHat = false;
			state.headEquipment = ItemStack.EMPTY;
			state.headItem.clear();
			state.wornHeadType = null;
			state.wornHeadProfile = null;
		}

		// Render the features without a second world-space hitbox, shadow or position offset.
		renderer.render(state, matrices, vertexConsumers, light);
		return true;
	}
}
