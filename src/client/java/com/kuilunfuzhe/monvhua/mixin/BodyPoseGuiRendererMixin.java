package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.bodypose.editor.viewport.PoseViewportRenderState;
import com.kuilunfuzhe.monvhua.features.bodypose.editor.viewport.PoseViewportRenderer;
import com.kuilunfuzhe.monvhua.features.bodypose.editor.BodyPoseEditorFragment;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Map;

@Mixin(GuiRenderer.class)
public abstract class BodyPoseGuiRendererMixin {
    @Shadow @Final @Mutable private Map<Class<? extends PictureInPictureRenderState>, PictureInPictureRenderer<?>> pictureInPictureRenderers;
    @Shadow @Final private MultiBufferSource.BufferSource bufferSource;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void monvhua$registerPoseViewport(CallbackInfo ci) {
        pictureInPictureRenderers = new java.util.HashMap<>(pictureInPictureRenderers);
        pictureInPictureRenderers.put(PoseViewportRenderState.class, new PoseViewportRenderer(bufferSource));
    }

    @Inject(method = "incrementFrameNumber", at = @At("TAIL"))
    private void monvhua$releaseClosedViewport(CallbackInfo ci) {
        if (BodyPoseEditorFragment.activeInstance != null) return;
        if (pictureInPictureRenderers.get(PoseViewportRenderState.class) instanceof PoseViewportRenderer renderer
                && renderer.hasRendered()) {
            renderer.close();
            pictureInPictureRenderers.put(PoseViewportRenderState.class, new PoseViewportRenderer(bufferSource));
        }
    }
}
