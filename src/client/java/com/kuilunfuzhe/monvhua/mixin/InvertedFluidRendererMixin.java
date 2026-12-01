package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LiquidBlockRenderer.class)
public abstract class InvertedFluidRendererMixin {
    private static final ThreadLocal<Boolean> MONVHUA_MIRROR_FLUID_Y = ThreadLocal.withInitial(() -> false);

    @Inject(method = "tesselate", at = @At("HEAD"))
    private void monvhua$beginInvertedFluidRender(BlockAndTintGetter world, BlockPos pos, VertexConsumer vertexConsumer,
                                                 BlockState blockState, FluidState fluidState, CallbackInfo ci) {
        MONVHUA_MIRROR_FLUID_Y.set(world instanceof Level realWorld
                && GravityMagic.isInInvertedArea(realWorld.dimension(), pos.getCenter()));
    }

    @Inject(method = "tesselate", at = @At("RETURN"))
    private void monvhua$endInvertedFluidRender(BlockAndTintGetter world, BlockPos pos, VertexConsumer vertexConsumer,
                                               BlockState blockState, FluidState fluidState, CallbackInfo ci) {
        MONVHUA_MIRROR_FLUID_Y.set(false);
    }

    @ModifyArg(method = "tesselate",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/block/LiquidBlockRenderer;vertex(Lcom/mojang/blaze3d/vertex/VertexConsumer;FFFFFFFFI)V"),
            index = 2)
    private float monvhua$mirrorInvertedFluidY(float y) {
        return MONVHUA_MIRROR_FLUID_Y.get() ? 1.0F - y : y;
    }
}
