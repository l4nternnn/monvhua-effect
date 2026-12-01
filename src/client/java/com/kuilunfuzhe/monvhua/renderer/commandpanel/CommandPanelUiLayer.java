package com.kuilunfuzhe.monvhua.renderer.commandpanel;

import com.kuilunfuzhe.monvhua.client.commandpanel.CommandPanelItemUiState;
import com.kuilunfuzhe.monvhua.item.commandpanel.CommandPanelItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.renderer.base.GeoRenderState;

/** One attached screen pass, sharing the item's pose, pivot and scale. */
public final class CommandPanelUiLayer extends GeoRenderLayer<CommandPanelItem, GeoItemRenderer.RenderData, GeoRenderState> {

    public CommandPanelUiLayer(GeoItemRenderer<CommandPanelItem> renderer) {
        super(renderer);
    }

    @Override
    public void render(GeoRenderState state, PoseStack matrices, BakedGeoModel model,
                       net.minecraft.client.renderer.RenderType renderType,
                       MultiBufferSource vertices, VertexConsumer buffer,
                       int light, int overlay, int color) {
        if (!CommandPanelItemUiState.isVisible()) return;
        if (!state.getOrDefaultGeckolibData(DataTickets.ITEM_RENDER_PERSPECTIVE, ItemDisplayContext.NONE).firstPerson()) return;
        drawDisplay(matrices, vertices, light, overlay);
    }

    private static void drawDisplay(PoseStack matrices, MultiBufferSource vertices, int light, int overlay) {
        PanelUiTexture.render(matrices, vertices, light, overlay);
    }
}
