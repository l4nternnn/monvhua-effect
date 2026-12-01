package com.kuilunfuzhe.monvhua.mixin;

import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PlayerRenderState.class)
public interface PlayerEntityRenderStateAccessor {
    @Accessor("skin")
    PlayerSkin getSkinTextures();

    @Accessor("skin")
    void setSkinTextures(PlayerSkin skinTextures);
}
