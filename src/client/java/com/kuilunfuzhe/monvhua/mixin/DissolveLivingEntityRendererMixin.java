package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.dissolve.client.DissolveClientFeature;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class DissolveLivingEntityRendererMixin {
    @Shadow
    public abstract EntityModel<?> getModel();

    @Inject(
            method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", shift = At.Shift.AFTER),
            require = 0
    )
    private void monvhua$renderDissolveEdge(LivingEntityRenderState state, PoseStack matrices,
                                            MultiBufferSource vertexConsumers, int light, CallbackInfo ci) {
        if (state instanceof PlayerRenderState playerState && getModel() instanceof PlayerModel playerModel) {
            DissolveClientFeature.renderEdge(playerState, playerModel, matrices, vertexConsumers, light);
        }
    }
}
