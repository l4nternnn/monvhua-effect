package com.kuilunfuzhe.monvhua.features.forensics.viewport;

import com.kuilunfuzhe.monvhua.features.forensics.FrameResourcePool;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.PerspectiveProjectionMatrixBuffer;

/** Each deferred preview owns a separate color/depth target until GUI composition finishes. */
public final class EvidenceViewportRenderer extends PictureInPictureRenderer<EvidenceViewportRenderState> {
    private final FrameResourcePool<Target> targets;
    private boolean rendered;

    public EvidenceViewportRenderer(MultiBufferSource.BufferSource consumers) { super(consumers);targets=new FrameResourcePool<>(()->new Target(consumers),Target::close); }
    @Override public Class<EvidenceViewportRenderState> getRenderStateClass() { return EvidenceViewportRenderState.class; }
    @Override protected String getTextureLabel() { return "evidence viewport"; }

    @Override public void prepare(EvidenceViewportRenderState state, GuiRenderState gui, int scale) {
        rendered=true;targets.acquire().prepare(state,gui,scale);
    }

    public void beginFrame(){targets.beginFrame();rendered=false;}
    public boolean hasRendered(){return rendered;}
    @Override protected void renderToTexture(EvidenceViewportRenderState state,PoseStack ignored){throw new IllegalStateException("Viewport draws must use an independent target");}
    @Override public void close(){try{targets.close();}finally{super.close();}}

    private static final class Target extends PictureInPictureRenderer<EvidenceViewportRenderState> {
        private PerspectiveProjectionMatrixBuffer cameraProjection;
        Target(MultiBufferSource.BufferSource consumers){super(consumers);}
        @Override public Class<EvidenceViewportRenderState> getRenderStateClass(){return EvidenceViewportRenderState.class;}
        @Override protected String getTextureLabel(){return "evidence viewport target";}
        @Override public void prepare(EvidenceViewportRenderState state,GuiRenderState gui,int scale){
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

        @Override protected void renderToTexture(EvidenceViewportRenderState state, PoseStack ignored) {
            if (cameraProjection == null) cameraProjection = new PerspectiveProjectionMatrixBuffer("evidence viewport");
            RenderSystem.setProjectionMatrix(cameraProjection.getBuffer(state.frame().projection()),
                    ProjectionType.PERSPECTIVE);
            Minecraft.getInstance().gameRenderer.getLighting().setupFor(Lighting.Entry.PLAYER_SKIN);
            PoseStack matrices = new PoseStack();
            matrices.mulPose(state.frame().view());
            matrices.last().normal().set(state.frame().view()).invert().transpose();
            state.scene().render(matrices, bufferSource);
            bufferSource.endBatch();
        }

        @Override public void close() {
            try { super.close(); } finally {
                if (cameraProjection != null) cameraProjection.close();
                cameraProjection = null;
            }
        }
    }
}
