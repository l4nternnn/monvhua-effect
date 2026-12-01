package com.kuilunfuzhe.monvhua.mixin;

import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface DisplayEntityAccessor {
    @Invoker("updateRenderSubState")
    void monvhua$refreshData(boolean shouldLerp, float lerpProgress);
}
