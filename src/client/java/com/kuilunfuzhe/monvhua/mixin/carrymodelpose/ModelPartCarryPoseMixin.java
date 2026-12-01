package com.kuilunfuzhe.monvhua.mixin.carrymodelpose;

import com.kuilunfuzhe.monvhua.features.carryentity.CarryPoseModelApplier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ModelPart.class, priority = 2000)
public abstract class ModelPartCarryPoseMixin {
	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", at = @At("HEAD"), require = 0)
	private void monvhua$reapplyCarryPoseBeforePartRender(PoseStack matrices, VertexConsumer vertices, int light, int overlay, int color, CallbackInfo ci) {
		CarryPoseModelApplier.applyCurrentRenderContextBeforePartRender((ModelPart) (Object) this);
	}

	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V", at = @At("HEAD"), require = 0)
	private void monvhua$reapplyCarryPoseBeforePartRender(PoseStack matrices, VertexConsumer vertices, int light, int overlay, CallbackInfo ci) {
		CarryPoseModelApplier.applyCurrentRenderContextBeforePartRender((ModelPart) (Object) this);
	}
}
