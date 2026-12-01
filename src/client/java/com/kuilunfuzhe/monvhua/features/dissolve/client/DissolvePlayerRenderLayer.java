package com.kuilunfuzhe.monvhua.features.dissolve.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class DissolvePlayerRenderLayer {
    private DissolvePlayerRenderLayer() {
    }

    static void render(PlayerModel model, PoseStack matrices, MultiBufferSource consumers,
                       int light, ResourceLocation edgeTexture) {
        VertexConsumer vertices = consumers.getBuffer(DissolveRenderLayers.edge(edgeTexture));
        model.renderToBuffer(matrices, vertices, light, OverlayTexture.NO_OVERLAY);
    }
}
