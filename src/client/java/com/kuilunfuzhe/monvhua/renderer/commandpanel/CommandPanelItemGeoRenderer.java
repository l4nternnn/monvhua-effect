package com.kuilunfuzhe.monvhua.renderer.commandpanel;

import com.kuilunfuzhe.monvhua.item.commandpanel.CommandPanelItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;

/** Item renderer with context-specific sizing and first-person floating placement. */
public final class CommandPanelItemGeoRenderer extends GeoItemRenderer<CommandPanelItem> {
    /** Vanilla map-style transition and placement constants. */
    private static final float VIEW_ANGLE = 90.0F;
    private static final float MAP_TILT_RANGE = 75.0F;
    /** Static screen orientation, independent of the player's pitch. */
    private static final float MODEL_SCREEN_HEADING = 180.0F;
    private static final float FOLDED_SCALE = 1.20F;
    private static final float VIEW_SCALE = 1.80F;
    private static final float PIVOT_FROM_BOTTOM = 0.25F;
    private static final float MODEL_TOP_Z = -4.0F;
    private static final float MODEL_BOTTOM_Z = 4.05F;
    private static final double FIRST_PERSON_X_OFFSET = 0.575D;
    private static final double FOLDED_Y_OFFSET = -0.02D;
    private static final double VIEW_Y_OFFSET = 0.32D;
    private static final double FIRST_PERSON_Z_OFFSET = -0.28D;
    public CommandPanelItemGeoRenderer(GeoModel<CommandPanelItem> model) {
        super(model);
    }

    @Override
    public void scaleModelForRender(GeoRenderState state, float width, float height,
                                    PoseStack matrices, BakedGeoModel model, boolean reRender) {
        float scale = scaleFor(state);
        float previousWidth = this.scaleWidth;
        float previousHeight = this.scaleHeight;
        this.scaleWidth = scale;
        this.scaleHeight = scale;
        super.scaleModelForRender(state, width, height, matrices, model, reRender);
        this.scaleWidth = previousWidth;
        this.scaleHeight = previousHeight;
    }

    @Override
    public void adjustPositionForRender(GeoRenderState state, PoseStack matrices,
                                        BakedGeoModel model, boolean reRender) {
        super.adjustPositionForRender(state, matrices, model, reRender);
        if (reRender) return;

        ItemDisplayContext context = perspective(state);
        if (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) {
            applyMapTransform(matrices, state, -FIRST_PERSON_X_OFFSET);
        } else if (context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
            applyMapTransform(matrices, state, FIRST_PERSON_X_OFFSET);
        }
    }

    private static void applyMapTransform(PoseStack matrices, GeoRenderState state, double handX) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        float viewProgress = viewProgress(state);
        float mapAngle = 1.0F - viewProgress;
        float target = VIEW_ANGLE - MAP_TILT_RANGE * mapAngle;
        double yOffset = Mth.lerp(viewProgress, FOLDED_Y_OFFSET, VIEW_Y_OFFSET);

        // MatrixStack post-multiplies: local screen orientation is applied to
        // vertices before the dynamic tilt, without rotating the held position.
        matrices.translate(handX, yOffset, FIRST_PERSON_Z_OFFSET);
        double pivotZ = firstPersonPivotZ(firstPersonScale(viewProgress));
        matrices.translate(0.0D, 0.0D, pivotZ);
        matrices.mulPose(Axis.XP.rotationDegrees(target));
        matrices.translate(0.0D, 0.0D, -pivotZ);
        applyModelScreenOrientation(matrices);
    }

    private static float viewProgress(GeoRenderState state) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return 0.0F;
        float partialTick = state.getOrDefaultGeckolibData(DataTickets.PARTIAL_TICK, 0.0F);
        // Share the vanilla map curve for tilt, position, scale and pivot.
        // Pitch <= 4.5 is folded; pitch >= 49.5 is fully viewed.
        float pitch = client.player.getXRot(partialTick);
        float progress = Mth.clamp(1.0F - pitch / 45.0F + 0.1F, 0.0F, 1.0F);
        return 0.5F + 0.5F * Mth.cos(progress * Mth.PI);
    }

    private static float firstPersonScale(float viewProgress) {
        return Mth.lerp(viewProgress, FOLDED_SCALE, VIEW_SCALE);
    }

    private static double firstPersonPivotZ(float scale) {
        float modelPivotZ = MODEL_BOTTOM_Z
                - (MODEL_BOTTOM_Z - MODEL_TOP_Z) * PIVOT_FROM_BOTTOM;
        return modelPivotZ / 16.0D * scale;
    }

    private static void applyModelScreenOrientation(PoseStack matrices) {
        // The top marker is on +Z; GeckoLib bakes the right controls onto -X.
        // A local Y half-turn sends these to -Z/+X while preserving the +Y
        // screen normal. Positive X tilt then puts the marker above the screen.
        // Keep this in the shared model matrix so the attached UI follows it.
        matrices.mulPose(Axis.YP.rotationDegrees(MODEL_SCREEN_HEADING));
    }

    private static float scaleFor(GeoRenderState state) {
        return switch (perspective(state)) {
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> firstPersonScale(viewProgress(state));
            case GUI -> 0.13F;
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> 0.5F;
            case GROUND, FIXED -> 0.5F;
            default -> 0.10F;
        };
    }

    private static ItemDisplayContext perspective(GeoRenderState state) {
        return state.getOrDefaultGeckolibData(DataTickets.ITEM_RENDER_PERSPECTIVE, ItemDisplayContext.NONE);
    }
}
