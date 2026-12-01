package com.kuilunfuzhe.monvhua.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PlayerRenderer.class)
public interface PlayerEntityRendererInvoker {
    @Invoker("setupRotations")
    void monvhua$setupTransforms(PlayerRenderState state, PoseStack matrices, float bodyYaw, float baseHeight);

    @Invoker("scale")
    void monvhua$scale(PlayerRenderState state, PoseStack matrices);
}
