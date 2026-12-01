package com.kuilunfuzhe.monvhua.renderer.worlddisplay;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public record WorldDisplayContext(
        Minecraft client,
        WorldRenderContext worldRenderContext,
        PoseStack matrices,
        MultiBufferSource consumers,
        Vec3 cameraPos,
        Vec3 origin,
        float tickDelta,
        double animationTime,
        float openProgress,
        int light,
        float contentWidth,
        float contentHeight,
        float contentCenterY,
        Quaternionf billboardRotation
) {
    public static WorldDisplayContext from(Minecraft client, WorldRenderContext worldRenderContext,
                                           Vec3 cameraPos, Vec3 origin, float tickDelta,
                                           double animationTime, float openProgress,
                                           float contentWidth, float contentHeight, float contentCenterY) {
        int worldLight = LevelRenderer.getLightColor(
                client.level, BlockPos.containing(origin.x, origin.y + 0.5D, origin.z));
        // Thought-bubble displays are UI-like world overlays; retain a small amount of
        // world context while preventing underground displays from becoming invisible.
        int light = LightTexture.lightCoordsWithEmission(worldLight, 6);
        return new WorldDisplayContext(
                client,
                worldRenderContext,
                worldRenderContext.matrixStack(),
                worldRenderContext.consumers(),
                cameraPos,
                origin,
                tickDelta,
                animationTime,
                openProgress,
                light,
                contentWidth,
                contentHeight,
                contentCenterY,
                new Quaternionf(worldRenderContext.camera().rotation())
        );
    }
}
