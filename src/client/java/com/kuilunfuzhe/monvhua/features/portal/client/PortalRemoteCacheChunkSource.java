package com.kuilunfuzhe.monvhua.features.portal.client;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;

public record PortalRemoteCacheChunkSource(BlockPos sourcePos) implements PortalChunkSource {
    public PortalRemoteCacheChunkSource {
        sourcePos = sourcePos == null ? null : sourcePos.immutable();
    }

    @Override
    public LevelChunk getChunk(ClientLevel world, int chunkX, int chunkZ) {
        return PortalRemoteChunkCache.get(sourcePos, world, chunkX, chunkZ);
    }

    @Override
    public void appendActiveSections(ClientLevel world, LongOpenHashSet sections) {
        PortalRemoteChunkCache.appendSections(sourcePos, world, sections);
    }

    @Override
    public int loadedChunkCount(ClientLevel world) {
        return PortalRemoteChunkCache.size(sourcePos, world);
    }

    @Override
    public String debugSummary(ClientLevel world) {
        return PortalRemoteChunkCache.debugSummary(sourcePos, world);
    }
}
