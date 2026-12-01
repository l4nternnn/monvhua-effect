package com.kuilunfuzhe.monvhua.mixin.portal;

import com.kuilunfuzhe.monvhua.features.portal.client.PortalFramebufferRenderer;
import com.kuilunfuzhe.monvhua.features.portal.client.PortalRemoteChunkCache;
import com.kuilunfuzhe.monvhua.features.portal.client.PortalRemoteRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacketData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPortalLightUpdateMixin {
    @Inject(method = "applyLightData", at = @At("TAIL"))
    private void monvhua$rebuildRemotePortalChunkAfterLight(int chunkX, int chunkZ,
                                                            ClientboundLightUpdatePacketData data, boolean trustEdges,
                                                            CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (PortalRemoteRenderContext.isPortalPass()
                && client.level != null
                && PortalRemoteChunkCache.accepts(client.level, chunkX, chunkZ)) {
            PortalFramebufferRenderer.onRemoteChunkLoaded(chunkX, chunkZ);
        }
    }
}
