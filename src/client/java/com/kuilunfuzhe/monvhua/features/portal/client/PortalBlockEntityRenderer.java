package com.kuilunfuzhe.monvhua.features.portal.client;

import com.kuilunfuzhe.monvhua.features.portal.PortalBlock;
import com.kuilunfuzhe.monvhua.features.portal.PortalBlockEntity;
import com.kuilunfuzhe.monvhua.features.portal.PortalFrame;
import com.kuilunfuzhe.monvhua.features.portal.PortalLinkData;
import com.kuilunfuzhe.monvhua.features.portal.PortalViewConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class PortalBlockEntityRenderer implements BlockEntityRenderer<PortalBlockEntity> {
    private static final ResourceLocation FALLBACK_TEXTURE = ResourceLocation.fromNamespaceAndPath("monvhua", "textures/block/1testblock.png");
    public PortalBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(PortalBlockEntity entity, float tickDelta, PoseStack matrices,
                       MultiBufferSource vertexConsumers, int light, int overlay, Vec3 cameraPos) {
        if (!entity.isController() || PortalFramebufferRenderer.isRenderingPortalView()) {
            return;
        }

        Direction facing = entity.getBlockState().hasProperty(PortalBlock.FACING)
                ? entity.getBlockState().getValue(PortalBlock.FACING)
                : Direction.NORTH;
        PortalFrame entityFrame = entity.getFrame();
        double cameraSide = cameraPos.subtract(entityFrame.center())
                .dot(entityFrame.normal());
        if (cameraSide <= 0.0D) {
            return;
        }
        PortalLinkData link = entity.getLinkData();
        PortalFramebufferRenderer.offerVisiblePortal(entity, cameraPos);
        if (entity.isActive() && link != null && PortalFramebufferRenderer.shouldUseLiveScreenComposite(entity)) {
            return;
        }

        ResourceLocation portalTexture = entity.isActive() && link != null
                ? PortalFramebufferRenderer.getTextureIdFor(entity)
                : null;
        boolean portalSurface = portalTexture != null;
        int color = portalSurface ? 0xFFFFFFFF : colorForState(entity, link);
        RenderType layer = portalSurface
                ? PortalRenderLayers.surface(portalTexture)
                : RenderType.entityTranslucent(FALLBACK_TEXTURE);
        VertexConsumer vertices = vertexConsumers.getBuffer(layer);
        Matrix4f matrix = matrices.last().pose();
        boolean baseReverse = facing == Direction.SOUTH || facing == Direction.EAST || facing == Direction.DOWN;
        boolean reverseU = portalSurface ? PortalViewConfig.PORTAL_VIEW_FLIP_U : baseReverse;
        renderFace(matrix, vertices, facing, color, light, overlay,
                entity.getPortalWidth(), entity.getPortalHeight(), reverseU, portalSurface);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 160;
    }

    private static int colorForState(PortalBlockEntity entity, PortalLinkData link) {
        if (!entity.isController()) {
            return 0x33404050;
        }
        if (link == null) {
            return 0x66404050;
        }
        if (!entity.isActive()) {
            return 0xAA508088;
        }
        return colorFor(link, entity.getBlockPos().asLong());
    }

    private static int colorFor(PortalLinkData link, long seed) {
        long value = link.targetPos().asLong() ^ seed;
        int r = 56 + (int) (value & 0x3F);
        int g = 148 + (int) ((value >> 8) & 0x3F);
        int b = 190 + (int) ((value >> 16) & 0x3F);
        return 0xCC000000 | (r << 16) | (g << 8) | b;
    }

    private static void renderFace(Matrix4f matrix, VertexConsumer vertices, Direction facing, int argb,
                                   int light, int overlay, int width, int height,
                                   boolean reverseU, boolean portalSurface) {
        float a = ((argb >>> 24) & 0xFF) / 255.0F;
        float r = ((argb >>> 16) & 0xFF) / 255.0F;
        float g = ((argb >>> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        float w = Math.max(1, width);
        float h = Math.max(1, height);
        float horizontalInset = (float) PortalViewConfig.PORTAL_SURFACE_HORIZONTAL_INSET;
        float verticalInset = (float) PortalViewConfig.PORTAL_SURFACE_VERTICAL_INSET;
        double halfWidth = Math.max(0.01D, w * 0.5D - horizontalInset);
        double halfHeight = Math.max(0.01D, h * 0.5D - verticalInset);
        PortalFrame frame = PortalFrame.local(facing, width, height);
        Vec3 renderWidthAxis = frame.widthAxis();
        Vec3 renderHeightAxis = frame.heightAxis();
        Vec3 center = frame.center();
        Vec3 bottomLeft = center
                .subtract(renderWidthAxis.scale(halfWidth))
                .subtract(renderHeightAxis.scale(halfHeight));
        Vec3 bottomRight = center
                .add(renderWidthAxis.scale(halfWidth))
                .subtract(renderHeightAxis.scale(halfHeight));
        Vec3 topRight = center
                .add(renderWidthAxis.scale(halfWidth))
                .add(renderHeightAxis.scale(halfHeight));
        Vec3 topLeft = center
                .subtract(renderWidthAxis.scale(halfWidth))
                .add(renderHeightAxis.scale(halfHeight));
        float nx = (float) frame.normal().x;
        float ny = (float) frame.normal().y;
        float nz = (float) frame.normal().z;
        float u0 = reverseU ? 1.0F : 0.0F;
        float u1 = reverseU ? 0.0F : 1.0F;

        vertex(matrix, vertices, bottomLeft, u0, 0.0F, r, g, b, a,
                light, overlay, nx, ny, nz, portalSurface);
        vertex(matrix, vertices, bottomRight, u1, 0.0F, r, g, b, a,
                light, overlay, nx, ny, nz, portalSurface);
        vertex(matrix, vertices, topRight, u1, 1.0F, r, g, b, a,
                light, overlay, nx, ny, nz, portalSurface);
        vertex(matrix, vertices, topLeft, u0, 1.0F, r, g, b, a,
                light, overlay, nx, ny, nz, portalSurface);
    }

    private static void vertex(Matrix4f matrix, VertexConsumer vertices,
                               Vec3 pos,
                               float u, float v,
                               float r, float g, float b, float a,
                               int light, int overlay, float nx, float ny, float nz,
                               boolean portalSurface) {
        if (portalSurface) {
            vertices.addVertex(matrix, (float) pos.x, (float) pos.y, (float) pos.z)
                    .setUv(u, v)
                    .setColor(r, g, b, a);
            return;
        }
        vertices.addVertex(matrix, (float) pos.x, (float) pos.y, (float) pos.z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(nx, ny, nz);
    }
}
