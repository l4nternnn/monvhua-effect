package com.kuilunfuzhe.monvhua.mixin;
import com.kuilunfuzhe.monvhua.features.forensics.viewport.*;
import net.minecraft.client.gui.render.*;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Map;

@Mixin(GuiRenderer.class)
public abstract class EvidenceGuiRendererMixin {
    @Shadow @Final @Mutable private Map<Class<? extends PictureInPictureRenderState>, PictureInPictureRenderer<?>> pictureInPictureRenderers;
    @Shadow @Final private MultiBufferSource.BufferSource bufferSource;
    @Inject(method="<init>",at=@At("TAIL"))
    private void evidence$register(CallbackInfo ci) {
        pictureInPictureRenderers=new java.util.HashMap<>(pictureInPictureRenderers);
        pictureInPictureRenderers.put(EvidenceViewportRenderState.class,new EvidenceViewportRenderer(bufferSource));
    }
    @Inject(method="incrementFrameNumber",at=@At("TAIL"))
    private void evidence$beginFrame(CallbackInfo ci) {
        if(pictureInPictureRenderers.get(EvidenceViewportRenderState.class) instanceof EvidenceViewportRenderer renderer)renderer.beginFrame();
    }
}
