package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.forensics.EvidencePanelTexture;
import com.kuilunfuzhe.monvhua.features.forensics.cards.ClueSnapshotTexture;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Override dimensions only for the dedicated panel renderer, never the actual window. */
@Mixin(GuiRenderer.class)
public abstract class EvidencePanelGuiSizeMixin {
    @Redirect(method="draw",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/platform/Window;getWidth()I"))
    private int evidence$width(Window window){return ClueSnapshotTexture.isRendering(this)?ClueSnapshotTexture.WIDTH:EvidencePanelTexture.isRendering(this)?EvidencePanelTexture.LOGICAL_WIDTH*EvidencePanelTexture.renderScale():window.getWidth();}
    @Redirect(method={"draw","enableScissor"},at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/platform/Window;getHeight()I"))
    private int evidence$height(Window window){return ClueSnapshotTexture.isRendering(this)?ClueSnapshotTexture.HEIGHT:EvidencePanelTexture.isRendering(this)?EvidencePanelTexture.LOGICAL_HEIGHT*EvidencePanelTexture.renderScale():window.getHeight();}
    @Redirect(method={"draw","enableScissor","preparePictureInPicture","getGuiScaleInvalidatingItemAtlasIfChanged"},at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/platform/Window;getGuiScale()I"))
    private int evidence$scale(Window window){return ClueSnapshotTexture.isRendering(this)?ClueSnapshotTexture.SCALE:EvidencePanelTexture.isRendering(this)?EvidencePanelTexture.renderScale():window.getGuiScale();}
}
