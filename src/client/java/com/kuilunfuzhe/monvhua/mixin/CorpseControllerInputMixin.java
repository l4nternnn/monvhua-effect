package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.physics_preview.CorpseControllerClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Minecraft.class)
public abstract class CorpseControllerInputMixin {
    @Shadow private int rightClickDelay;
    @Inject(method="startAttack",at=@At("HEAD"),cancellable=true)
    private void monvhua$corpseAttack(CallbackInfoReturnable<Boolean> cir){if(com.kuilunfuzhe.monvhua.features.physics_preview.CorpseGrabClient.holding()||CorpseControllerClient.attack())cir.setReturnValue(false);}
    @Inject(method="startUseItem",at=@At("HEAD"),cancellable=true)
    private void monvhua$corpseUse(CallbackInfo ci){if(com.kuilunfuzhe.monvhua.features.physics_preview.RemoteCorpsePhysics.rescueDowned()||com.kuilunfuzhe.monvhua.features.physics_preview.CorpseGrabClient.holding()||com.kuilunfuzhe.monvhua.features.binding.PlayerBindingClient.tryBindCorpse()||CorpseControllerClient.use()){rightClickDelay=4;ci.cancel();}}
}
