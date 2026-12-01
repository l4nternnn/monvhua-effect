package com.kuilunfuzhe.monvhua.mixin.multiple_perspectives;

import com.kuilunfuzhe.monvhua.features.mirror.FramebufferOverride;
import com.kuilunfuzhe.monvhua.features.portal.client.PortalFramebufferOverride;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkSectionLayerGroup.class)
public class BlockRenderLayerGroupFramebufferMixin {
    @Inject(method = "outputTarget", at = @At("HEAD"), cancellable = true)
    private void monvhua$getMirrorFramebufferOverride(CallbackInfoReturnable<RenderTarget> cir) {
        RenderTarget override = PortalFramebufferOverride.get();
		if (override == null) {
			override = FramebufferOverride.getOverride();
		}
		if (override != null) {
			cir.setReturnValue(override);
		}
	}
}
