package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.carryentity.CarryAttachmentRenderState;
import com.kuilunfuzhe.monvhua.features.paint.PlayerSkinPaintManager;
import com.kuilunfuzhe.monvhua.features.dissolve.client.DissolveClientFeature;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {

    @Inject(method = "scale(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;)V",
            at = @At("HEAD"), cancellable = true)
    private void monvhua$useAttachmentScale(PlayerEntityRenderState state, MatrixStack matrices, CallbackInfo ci) {
        if (CarryAttachmentRenderState.isRenderingAttachedCarriedEntity()
                && CarryAttachmentRenderState.getRenderingAttachedCarriedEntityId() == state.id) {
            // The carried camera and pose use the entity's base scale.
            ci.cancel();
        }
    }

    @Inject(method = "updateRenderState", at = @At("RETURN"))
    private void monvhua$overridePaintedSkinTexture(AbstractClientPlayerEntity player, PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
        com.kuilunfuzhe.monvhua.features.forensics.blood.BodyStainClient.capture(state,player.getUuid());
        Identifier paintedId = PlayerSkinPaintManager.getPaintedTexture(player.getUuid());
        if (paintedId != null) {
            SkinTextures original = ((PlayerEntityRenderStateAccessor) state).getSkinTextures();
            if (original != null) {
                SkinTextures modified = new SkinTextures(
                        paintedId,
                        original.textureUrl(),
                        original.capeTexture(),
                        original.elytraTexture(),
                        original.model(),
                        original.secure()
                );
                ((PlayerEntityRenderStateAccessor) state).setSkinTextures(modified);
            }
        }
        DissolveClientFeature.overrideSkinTexture(player, state);
    }
}
