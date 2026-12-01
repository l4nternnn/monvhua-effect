package com.kuilunfuzhe.monvhua.renderer.worlddisplay;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.ChestModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.Material;
import net.minecraft.util.Mth;

public final class ChestWorldDisplay implements WorldDisplay {
    private static final float MODEL_UNIT = 1.0F / 16.0F;
    // 1.21.8 model data: the base is 14x10x14 at y=0, and the lid is
    // 14x5x14 at y=9. At a fully open pitch (-PI/2), its top reaches y=23.
    private static final float MODEL_WIDTH = 14.0F * MODEL_UNIT;
    private static final float MODEL_DEPTH = 14.0F * MODEL_UNIT;
    private static final float MODEL_CENTER_Y = 11.5F * MODEL_UNIT;
    private static final float YAW_DEGREES = -45.0F;
    private static ChestModel model;
    private static Material sprite;

    @Override
    public void render(WorldDisplayContext context) {
        if (model == null) {
            ModelPart root = context.client().getEntityModels().bakeLayer(ModelLayers.CHEST);
            model = new ChestModel(root);
            sprite = Sheets.CHEST_LOCATION;
        }
        // ChestBlockModel already converts vanilla lid progress to its negative X rotation.
        model.setupAnim(context.openProgress());

        PoseStack matrices = context.matrices();
        matrices.pushPose();
        matrices.translate(
                context.origin().x - context.cameraPos().x,
                context.origin().y - context.cameraPos().y,
                context.origin().z - context.cameraPos().z
        );
        matrices.mulPose(context.billboardRotation());
        // The billboard supplies the camera-facing basis. Keep the chest pose
        // level in that basis; only the fixed yaw gives the requested 3/4 view.
        matrices.translate(0.0F, context.contentCenterY(), 0.0F);
        matrices.mulPose(Axis.YP.rotationDegrees(YAW_DEGREES));

        float yaw = (float) Math.toRadians(Math.abs(YAW_DEGREES));
        float projectedWidth = MODEL_WIDTH * Mth.cos(yaw) + MODEL_DEPTH * Mth.sin(yaw);
        float widthScale = context.contentWidth() * 0.88F / projectedWidth;
        // The normal bubble is intentionally shallow. Size from its horizontal
        // content span so the fixed three-quarter view remains readable; the
        // open lid may extend beyond the shallow slot, as in the target view.
        float scale = widthScale;
        matrices.scale(scale, scale, scale);
        // ModelPart writes cuboid coordinates in sixteenths. Center its real
        // normalized full-open bounds (x/z=1..15, y=0..23), rather than pixels.
        matrices.translate(-0.5F, -MODEL_CENTER_Y, -0.5F);
        VertexConsumer vertices = sprite.buffer(
                context.consumers(), WorldDisplayRenderLayers::chest);
        model.renderToBuffer(matrices, vertices, context.light(), OverlayTexture.NO_OVERLAY);
        matrices.popPose();
    }
}
