package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.carryentity.CarryAttachmentRenderState;
import com.kuilunfuzhe.monvhua.features.paint.PlayerSkinPaintManager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import com.kuilunfuzhe.monvhua.features.dissolve.client.DissolveClientFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public class PlayerEntityRendererMixin {

    @Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At("HEAD"), cancellable = true)
    private void monvhua$useAttachmentScale(PlayerRenderState state, PoseStack matrices, CallbackInfo ci) {
        if (CarryAttachmentRenderState.isRenderingAttachedCarriedEntity()
                && CarryAttachmentRenderState.getRenderingAttachedCarriedEntityId() == state.id) {
            // The carried camera and pose use the entity's base scale.
            ci.cancel();
        }
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void monvhua$overridePaintedSkinTexture(AbstractClientPlayer player, PlayerRenderState state, float tickDelta, CallbackInfo ci) {
        com.kuilunfuzhe.monvhua.features.forensics.blood.BodyStainClient.capture(state,player.getUUID());
        com.kuilunfuzhe.monvhua.features.evil_eyes.WallEyeParasiteClient.capture(state, player.getUUID());
        ResourceLocation paintedId = PlayerSkinPaintManager.getPaintedTexture(player.getUUID());
        if (paintedId != null) {
            PlayerSkin original = ((PlayerEntityRenderStateAccessor) state).getSkinTextures();
            if (original != null) {
                PlayerSkin modified = new PlayerSkin(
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
