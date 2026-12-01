package com.kuilunfuzhe.monvhua.mixin;
import com.kuilunfuzhe.monvhua.features.physics_preview.CorpseGrabClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=Entity.class,priority=1200)
public abstract class CorpseGrabLookMixin {
    @Inject(method="turn",at=@At("HEAD"),cancellable=true)
    private void grabLook(double x,double y,CallbackInfo ci){if((Object)this==Minecraft.getInstance().player&&CorpseGrabClient.look(x,y))ci.cancel();}
}
