package com.kuilunfuzhe.monvhua.renderer.worlddisplay;

import com.kuilunfuzhe.monvhua.features.mirror.FramebufferOverride;
import com.kuilunfuzhe.monvhua.features.portal.client.PortalFramebufferTexture;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ChestModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.PerspectiveProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.pipeline.TextureTarget;

/** Renders world-display models into a camera-independent transparent texture. */
public final class WorldDisplayTextureRenderer {
    private static final int WIDTH = 256;
    private static final int HEIGHT = 108;
    private static final float ASPECT = WIDTH / (float) HEIGHT;
    private static final ResourceLocation TEXTURE_ID = ResourceLocation.fromNamespaceAndPath(
            "monvhua", "dynamic/world_display"
    );
    private static final PerspectiveProjectionMatrixBuffer PROJECTION =
            new PerspectiveProjectionMatrixBuffer("monvhua world display projection");
    private static final Map<Integer, WorldDisplayViewProfile> VIEW_PROFILES = new HashMap<>();

    static {
        VIEW_PROFILES.put(17, WorldDisplayViewProfile.CHEST);
    }

    private static TextureTarget framebuffer;
    private static PortalFramebufferTexture texture;
    private static ByteBufferBuilder displayAllocator;
    private static MultiBufferSource.BufferSource displayConsumers;
    private static ChestModel chestModel;
    private static Material chestSprite;

    private WorldDisplayTextureRenderer() {
    }

    public static ResourceLocation textureId() {
        return TEXTURE_ID;
    }

    public static void render(int contentId, Minecraft client, float animationProgress) {
        WorldDisplayViewProfile view = VIEW_PROFILES.get(contentId);
        if (contentId == 17 && view != null) {
            renderChest(client, animationProgress, view);
        }
    }

    public static void registerViewProfile(int contentId, WorldDisplayViewProfile profile) {
        if (profile != null) {
            VIEW_PROFILES.put(contentId, profile);
        } else {
            VIEW_PROFILES.remove(contentId);
        }
    }

    public static void renderChest(Minecraft client, float openProgress) {
        renderChest(client, openProgress, WorldDisplayViewProfile.CHEST);
    }

    private static void renderChest(Minecraft client, float openProgress,
                                    WorldDisplayViewProfile view) {
        if (client == null || client.level == null) {
            return;
        }
        ensureResources(client);
        if (framebuffer == null) {
            return;
        }
        if (chestModel == null) {
            chestModel = new ChestModel(
                    client.getEntityModels().bakeLayer(ModelLayers.CHEST)
            );
            chestSprite = Sheets.CHEST_LOCATION;
        }

        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                framebuffer.getColorTexture(),
                0x00000000,
                framebuffer.getDepthTexture(),
                1.0
        );

        GpuTextureView previousColor = RenderSystem.outputColorTextureOverride;
        GpuTextureView previousDepth = RenderSystem.outputDepthTextureOverride;
        RenderSystem.backupProjectionMatrix();
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.identity();
        FramebufferOverride.setOverride(framebuffer);
        RenderSystem.outputColorTextureOverride = framebuffer.getColorTextureView();
        RenderSystem.outputDepthTextureOverride = framebuffer.getDepthTextureView();
        int previousWidth = Math.max(1, client.getMainRenderTarget().width);
        int previousHeight = Math.max(1, client.getMainRenderTarget().height);
        GlStateManager._viewport(0, 0, WIDTH, HEIGHT);

        try {
            Matrix4f projection = new Matrix4f().setOrtho(
                    -ASPECT, ASPECT, -1.0F, 1.0F, -10.0F, 10.0F
            );
            RenderSystem.setProjectionMatrix(PROJECTION.getBuffer(projection), ProjectionType.ORTHOGRAPHIC);

            chestModel.setupAnim(openProgress);
            PoseStack matrices = new PoseStack();
            matrices.translate(view.offsetX(), view.offsetY(), 0.0F);
            matrices.mulPose(Axis.ZP.rotationDegrees(view.roll()));
            matrices.mulPose(Axis.YP.rotationDegrees(view.yaw()));
            matrices.mulPose(Axis.XP.rotationDegrees(view.pitch()));
            matrices.scale(1.68F * view.scale(), 1.68F * view.scale(), 1.68F * view.scale());
            matrices.translate(-0.5F, -0.72F, -0.5F);

            RenderType layer = RenderType.entityCutoutNoCull(chestSprite.atlasLocation());
            chestModel.renderToBuffer(
                    matrices,
                    chestSprite.buffer(displayConsumers, ignored -> layer),
                    0x00F000F0,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY
            );
            displayConsumers.endBatch();
        } finally {
            GlStateManager._viewport(0, 0, previousWidth, previousHeight);
            modelView.popMatrix();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.outputColorTextureOverride = previousColor;
            RenderSystem.outputDepthTextureOverride = previousDepth;
            FramebufferOverride.clearOverride();
        }
    }

    public static void cleanup(Minecraft client) {
        if (texture != null && client != null) {
            client.getTextureManager().release(TEXTURE_ID);
        }
        texture = null;
        if (framebuffer != null) {
            framebuffer.destroyBuffers();
            framebuffer = null;
        }
        if (displayAllocator != null) {
            displayAllocator.close();
            displayAllocator = null;
            displayConsumers = null;
        }
        chestModel = null;
        chestSprite = null;
    }

    private static void ensureResources(Minecraft client) {
        if (framebuffer == null) {
            framebuffer = new TextureTarget("monvhua_world_display", WIDTH, HEIGHT, true);
        }
        if (texture == null) {
            texture = new PortalFramebufferTexture();
            texture.setFramebuffer(framebuffer);
            client.getTextureManager().register(TEXTURE_ID, texture);
        }
        if (displayConsumers == null) {
            displayAllocator = new ByteBufferBuilder(256 * 1024);
            displayConsumers = MultiBufferSource.immediate(displayAllocator);
        }
    }
}
