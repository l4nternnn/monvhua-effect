package com.kuilunfuzhe.monvhua.renderer.activity;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.features.mirror.FramebufferOverride;
import com.kuilunfuzhe.monvhua.features.portal.client.PortalFramebufferTexture;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.PerspectiveProjectionMatrixBuffer;
import net.minecraft.resources.ResourceLocation;

/**
 * Produces activity bubbles with their native shader off-screen. The final world quad then uses
 * an Iris-known entity render layer, preserving normal world depth testing.
 */
public final class UiActivityBubbleTextureRenderer {
    private static final int WIDTH = 512;
    private static final int HEIGHT = 346;
    private static final long UNUSED_SLOT_LIFETIME_MS = 15_000L;
    private static final PerspectiveProjectionMatrixBuffer PROJECTION =
            new PerspectiveProjectionMatrixBuffer("monvhua activity bubble texture projection");
    private static final Map<UUID, Slot> SLOTS = new HashMap<>();

    private UiActivityBubbleTextureRenderer() {
    }

    public static ResourceLocation render(UUID owner, Minecraft client, ResourceLocation contentTexture,
                                    float reveal, float phase, int contentId, int styleAlpha) {
        if (owner == null || client == null) {
            return null;
        }

        Slot slot = SLOTS.computeIfAbsent(owner, UiActivityBubbleTextureRenderer::createSlot);
        slot.ensureRegistered(client);
        if (slot.framebuffer == null || slot.textureId == null) {
            return null;
        }

        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                slot.framebuffer.getColorTexture(),
                0x00000000,
                slot.framebuffer.getDepthTexture(),
                1.0
        );

        GpuTextureView previousColor = RenderSystem.outputColorTextureOverride;
        GpuTextureView previousDepth = RenderSystem.outputDepthTextureOverride;
        RenderSystem.backupProjectionMatrix();
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.identity();
        RenderTarget previousFramebufferOverride = FramebufferOverride.getOverride();
        int previousWidth = Math.max(1, client.getMainRenderTarget().width);
        int previousHeight = Math.max(1, client.getMainRenderTarget().height);
        FramebufferOverride.setOverride(slot.framebuffer);
        RenderSystem.outputColorTextureOverride = slot.framebuffer.getColorTextureView();
        RenderSystem.outputDepthTextureOverride = slot.framebuffer.getDepthTextureView();
        GlStateManager._viewport(0, 0, WIDTH, HEIGHT);

        try {
            RenderSystem.setProjectionMatrix(
                    PROJECTION.getBuffer(new Matrix4f().setOrtho(-1.0F, 1.0F, -1.0F, 1.0F, -10.0F, 10.0F)),
                    ProjectionType.ORTHOGRAPHIC
            );
            PoseStack matrices = new PoseStack();
            VertexConsumer vertices = slot.consumers.getBuffer(
                    contentTexture == null
                            ? UiActivityBubbleRenderLayers.bubble()
                            : UiActivityBubbleRenderLayers.bubble(contentTexture)
            );
            int revealByte = Math.round(reveal * 255.0F);
            int phaseByte = Math.round(phase * 255.0F);
            int contentByte = Math.clamp(contentId, 0, 255);
            int styleByte = Math.clamp(styleAlpha, 0, 255);
            Matrix4f positionMatrix = matrices.last().pose();
            emitBubbleVertex(vertices, positionMatrix, -1.0F, -1.0F, 0.0F, 0.0F,
                    revealByte, phaseByte, contentByte, styleByte);
            emitBubbleVertex(vertices, positionMatrix, 1.0F, -1.0F, 1.0F, 0.0F,
                    revealByte, phaseByte, contentByte, styleByte);
            emitBubbleVertex(vertices, positionMatrix, 1.0F, 1.0F, 1.0F, 1.0F,
                    revealByte, phaseByte, contentByte, styleByte);
            emitBubbleVertex(vertices, positionMatrix, -1.0F, 1.0F, 0.0F, 1.0F,
                    revealByte, phaseByte, contentByte, styleByte);
            slot.consumers.endBatch();
            slot.lastUsedMillis = Util.getMillis();
            return slot.textureId;
        } finally {
            GlStateManager._viewport(0, 0, previousWidth, previousHeight);
            modelView.popMatrix();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.outputColorTextureOverride = previousColor;
            RenderSystem.outputDepthTextureOverride = previousDepth;
            if (previousFramebufferOverride == null) {
                FramebufferOverride.clearOverride();
            } else {
                FramebufferOverride.setOverride(previousFramebufferOverride);
            }
        }
    }

    /** Releases all per-player GPU resources, for example when leaving a world. */
    public static void clear() {
        for (Slot slot : SLOTS.values()) {
            slot.close(Minecraft.getInstance());
        }
        SLOTS.clear();
    }

    public static void trimInactive(Minecraft client, long nowMillis) {
        Iterator<Map.Entry<UUID, Slot>> iterator = SLOTS.entrySet().iterator();
        while (iterator.hasNext()) {
            Slot slot = iterator.next().getValue();
            if (nowMillis - slot.lastUsedMillis > UNUSED_SLOT_LIFETIME_MS) {
                slot.close(client);
                iterator.remove();
            }
        }
    }

    private static Slot createSlot(UUID owner) {
        return new Slot(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "dynamic/activity_bubble/" + owner));
    }

    private static void emitBubbleVertex(VertexConsumer vertices, Matrix4f matrix, float x, float y, float u, float v,
                                         int reveal, int phase, int contentId, int style) {
        vertices.addVertex(matrix, x, y, 0.0F)
                .setUv(u, v)
                .setColor(reveal, phase, contentId, style);
    }

    private static final class Slot {
        private final ResourceLocation textureId;
        private TextureTarget framebuffer;
        private PortalFramebufferTexture texture;
        private ByteBufferBuilder allocator;
        private MultiBufferSource.BufferSource consumers;
        private long lastUsedMillis;
        private boolean registered;

        private Slot(ResourceLocation textureId) {
            this.textureId = textureId;
            this.lastUsedMillis = Util.getMillis();
        }

        private void ensureRegistered(Minecraft client) {
            if (framebuffer == null) {
                framebuffer = new TextureTarget("monvhua_activity_bubble", WIDTH, HEIGHT, true);
            }
            if (texture == null) {
                texture = new PortalFramebufferTexture();
                texture.setFramebuffer(framebuffer);
                texture.setLinearFiltering();
            }
            if (!registered) {
                client.getTextureManager().register(textureId, texture);
                registered = true;
            }
            if (consumers == null) {
                allocator = new ByteBufferBuilder(64 * 1024);
                consumers = MultiBufferSource.immediate(allocator);
            }
        }

        private void close(Minecraft client) {
            if (registered && client != null) {
                client.getTextureManager().release(textureId);
            }
            registered = false;
            texture = null;
            if (framebuffer != null) {
                framebuffer.destroyBuffers();
                framebuffer = null;
            }
            if (allocator != null) {
                allocator.close();
                allocator = null;
                consumers = null;
            }
        }
    }
}
