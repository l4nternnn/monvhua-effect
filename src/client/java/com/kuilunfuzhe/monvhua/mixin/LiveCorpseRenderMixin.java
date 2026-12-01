package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.physics_preview.LiveCorpseRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
public abstract class LiveCorpseRenderMixin {
    @Inject(method="render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("HEAD"),cancellable=true)
    private void monvhua$liveCorpse(Entity entity,double x,double y,double z,float tickProgress,PoseStack matrices,MultiBufferSource consumers,int light,CallbackInfo ci) {
        if(LiveCorpseRenderer.hides(entity))ci.cancel();
    }
}
