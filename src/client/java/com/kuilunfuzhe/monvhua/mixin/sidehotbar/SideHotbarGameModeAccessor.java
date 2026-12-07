package com.kuilunfuzhe.monvhua.mixin.sidehotbar;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MultiPlayerGameMode.class)
public interface SideHotbarGameModeAccessor {
    @Invoker("ensureHasSentCarriedItem")
    void monvhua$sendVanillaSelection();
}
