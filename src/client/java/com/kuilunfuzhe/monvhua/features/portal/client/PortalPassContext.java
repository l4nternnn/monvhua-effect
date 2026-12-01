package com.kuilunfuzhe.monvhua.features.portal.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

public record PortalPassContext(BlockPos sourcePos, PortalChunkSource chunkSource) {
    public PortalPassContext {
        if (sourcePos == null && chunkSource != null) {
            sourcePos = chunkSource.sourcePos();
        }
        sourcePos = sourcePos == null ? null : sourcePos.immutable();
    }

    public static PortalPassContext remoteCache(BlockPos sourcePos) {
        if (sourcePos == null) {
            return null;
        }
        return new PortalPassContext(sourcePos, new PortalRemoteCacheChunkSource(sourcePos));
    }

    public String debugSummary(ClientLevel world) {
        return chunkSource == null
                ? "chunkSource=null source=" + sourcePos
                : chunkSource.debugSummary(world);
    }
}
