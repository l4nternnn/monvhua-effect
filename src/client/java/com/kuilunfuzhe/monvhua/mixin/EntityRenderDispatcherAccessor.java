package com.kuilunfuzhe.monvhua.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityRenderDispatcher.class)
public interface EntityRenderDispatcherAccessor {
    @Accessor("camera")
    Camera monvhua$getCamera();

    @Accessor("camera")
    void monvhua$setCamera(Camera camera);
}
