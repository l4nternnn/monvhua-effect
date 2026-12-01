package com.kuilunfuzhe.monvhua.features.bodypose.editor.viewport;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.PerspectiveProjectionMatrixBuffer;

/** Reuses Minecraft's GUI color/depth targets, resize and premultiplied-alpha composition. */
public final class PoseViewportRenderer extends PictureInPictureRenderer<PoseViewportRenderState> {
    private PerspectiveProjectionMatrixBuffer cameraProjection;
    private boolean rendered;

    public PoseViewportRenderer(MultiBufferSource.BufferSource consumers) { super(consumers); }
    @Override public Class<PoseViewportRenderState> getRenderStateClass() { return PoseViewportRenderState.class; }
    @Override protected String getTextureLabel() { return "body pose viewport"; }

    @Override public void prepare(PoseViewportRenderState state, GuiRenderState gui, int scale) {
        rendered = true;
        var color = RenderSystem.outputColorTextureOverride;
        var depth = RenderSystem.outputDepthTextureOverride;
        var projection = RenderSystem.getProjectionMatrixBuffer();
        var type = RenderSystem.getProjectionType();
        var lights = RenderSystem.getShaderLights();
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        try {
            modelView.identity();
            super.prepare(state, gui, scale);
        } finally {
            modelView.popMatrix();
            RenderSystem.outputColorTextureOverride = color;
            RenderSystem.outputDepthTextureOverride = depth;
            RenderSystem.setProjectionMatrix(projection, type);
            RenderSystem.setShaderLights(lights);
        }
    }

    @Override protected void renderToTexture(PoseViewportRenderState state, PoseStack ignored) {
        if (cameraProjection == null) cameraProjection = new PerspectiveProjectionMatrixBuffer("body pose viewport");
        RenderSystem.setProjectionMatrix(cameraProjection.getBuffer(state.frame().projection()),
                state.frame().orthographic() ? ProjectionType.ORTHOGRAPHIC : ProjectionType.PERSPECTIVE);
        Minecraft.getInstance().gameRenderer.getLighting().setupFor(Lighting.Entry.PLAYER_SKIN);
        PoseStack matrices = new PoseStack();
        matrices.mulPose(state.frame().view());
        matrices.last().normal().set(state.frame().view()).invert().transpose();
        state.scene().render(matrices, bufferSource);
        bufferSource.endBatch();
    }

    public boolean hasRendered() { return rendered; }

    @Override public void close() {
        try { super.close(); } finally {
            if (cameraProjection != null) cameraProjection.close();
            cameraProjection = null;
        }
    }
}
