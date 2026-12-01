package com.kuilunfuzhe.monvhua.features.forensics.cards;

import com.kuilunfuzhe.monvhua.features.mirror.FramebufferOverride;
import com.kuilunfuzhe.monvhua.features.portal.client.PortalFramebufferTexture;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import java.util.UUID;

/** Captures all deferred snapshot renderers into one viewer-owned, immutable image. */
public final class ClueSnapshotTexture implements AutoCloseable {
    public static final int WIDTH=768,HEIGHT=576;
    public static final int SCALE=4;
    private static GuiRenderer active;
    private final ResourceLocation id=ResourceLocation.fromNamespaceAndPath("monvhua","dynamic/clue_image/"+UUID.randomUUID());
    private final GuiRenderState state=new GuiRenderState();
    private final ByteBufferBuilder allocator=new ByteBufferBuilder(512*1024);
    private final GuiRenderer renderer=new GuiRenderer(state,MultiBufferSource.immediate(allocator),List.of());
    private final TextureTarget target=new TextureTarget("clue image",WIDTH,HEIGHT,true);
    private boolean closed;
    public ClueSnapshotTexture(){
        var texture=new PortalFramebufferTexture();texture.setFramebuffer(target);texture.setLinearFiltering();
        Minecraft.getInstance().getTextureManager().register(id,texture);
    }
    public static boolean isRendering(Object renderer){return active==renderer;}
    public ResourceLocation id(){return id;}
    public void draw(GuiGraphics context,double x,double y,double width,double height){
        // Framebuffer textures use bottom-left texture coordinates; GUI images use top-left.
        context.pose().pushMatrix();
        try{
            context.pose().translate((float)x,(float)y);
            context.pose().scale((float)(width/WIDTH),(float)(height/HEIGHT));
            // Flip UVs rather than geometry: negative geometry scale is culled by GUI rendering.
            context.blit(id,0,0,WIDTH,HEIGHT,0,1,1,0);
        }finally{context.pose().popMatrix();}
    }
    public void capture(ClueCardPackets.Detail detail){
        var color=RenderSystem.outputColorTextureOverride;var depth=RenderSystem.outputDepthTextureOverride;
        var projection=RenderSystem.getProjectionMatrixBuffer();var type=RenderSystem.getProjectionType();
        var lights=RenderSystem.getShaderLights();var oldTarget=FramebufferOverride.getOverride();
        var previous=active;var stack=RenderSystem.getModelViewStack();stack.pushMatrix();stack.identity();
        active=renderer;
        try{
            FramebufferOverride.setOverride(target);
            RenderSystem.outputColorTextureOverride=target.getColorTextureView();
            RenderSystem.outputDepthTextureOverride=target.getDepthTextureView();
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorTexture(),0xff554736,target.getDepthTexture(),1);
            renderer.incrementFrameNumber();
            ClueCardScreen.drawSnapshot(new GuiGraphics(Minecraft.getInstance(),state),detail,0,0,WIDTH/SCALE,HEIGHT/SCALE);
            renderer.render(RenderSystem.getShaderFog());
        }finally{
            state.reset();active=previous;stack.popMatrix();
            if(oldTarget==null)FramebufferOverride.clearOverride();else FramebufferOverride.setOverride(oldTarget);
            RenderSystem.outputColorTextureOverride=color;RenderSystem.outputDepthTextureOverride=depth;
            RenderSystem.setProjectionMatrix(projection,type);RenderSystem.setShaderLights(lights);
        }
    }
    @Override public void close(){
        if(closed)return;closed=true;
        try{renderer.close();}finally{try{allocator.close();}finally{
            Minecraft.getInstance().getTextureManager().release(id);target.destroyBuffers();
        }}
    }
}
