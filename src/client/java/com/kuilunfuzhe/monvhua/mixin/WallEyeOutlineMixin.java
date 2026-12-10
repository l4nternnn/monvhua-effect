package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.evil_eyes.WallEyeClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class WallEyeOutlineMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void monvhua$outlineWallEyeTarget(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        if (WallEyeClient.highlighted(entity)) callback.setReturnValue(true);
    }
}
