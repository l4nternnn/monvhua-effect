package com.kuilunfuzhe.monvhua.features.portal.client;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;

public interface PortalChunkSource {
    BlockPos sourcePos();

    LevelChunk getChunk(ClientLevel world, int chunkX, int chunkZ);

    void appendActiveSections(ClientLevel world, LongOpenHashSet sections);

    int loadedChunkCount(ClientLevel world);

    String debugSummary(ClientLevel world);
}
