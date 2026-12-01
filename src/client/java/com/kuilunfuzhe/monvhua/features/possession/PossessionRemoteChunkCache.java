package com.kuilunfuzhe.monvhua.features.possession;

import com.kuilunfuzhe.monvhua.features.portal.network.PortalPackets;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

public final class PossessionRemoteChunkCache {
    private static final Long2ObjectOpenHashMap<LevelChunk> CHUNKS = new Long2ObjectOpenHashMap<>();
    private static ClientLevel world;

    private PossessionRemoteChunkCache() {
    }

    public static void clear() {
        CHUNKS.clear();
        world = null;
    }

    public static void load(Minecraft client, PortalPackets.RemoteChunkS2C packet) {
        if (!PossessionClient.isActive() || client.level == null || packet == null) {
            return;
        }
        if (world != client.level) {
            CHUNKS.clear();
            world = client.level;
        }

        ClientboundLevelChunkPacketData data = packet.chunkData();
        LevelChunk chunk = CHUNKS.get(ChunkPos.asLong(packet.chunkX(), packet.chunkZ()));
        if (chunk == null) {
            chunk = new LevelChunk(client.level, new ChunkPos(packet.chunkX(), packet.chunkZ()));
            CHUNKS.put(chunk.getPos().toLong(), chunk);
        }
        FriendlyByteBuf sections = data.getReadBuffer();
        Map<Heightmap.Types, long[]> heightmaps = data.getHeightmaps();
        chunk.replaceWithPacketData(sections, heightmaps,
                data.getBlockEntitiesTagsConsumer(packet.chunkX(), packet.chunkZ()));
    }

    public static LevelChunk get(ClientLevel clientWorld, int chunkX, int chunkZ) {
        return world == clientWorld ? CHUNKS.get(ChunkPos.asLong(chunkX, chunkZ)) : null;
    }

    public static void appendActiveSections(ClientLevel clientWorld, LongOpenHashSet sections) {
        if (world != clientWorld) {
            return;
        }
        for (LevelChunk chunk : CHUNKS.values()) {
            LevelChunkSection[] chunkSections = chunk.getSections();
            for (int index = 0; index < chunkSections.length; index++) {
                if (!chunkSections[index].hasOnlyAir()) {
                    sections.add(SectionPos.asLong(
                            chunk.getPos().x,
                            clientWorld.getSectionYFromSectionIndex(index),
                            chunk.getPos().z
                    ));
                }
            }
        }
    }

    public static int loadedChunkCount(ClientLevel clientWorld) {
        return world == clientWorld ? CHUNKS.size() : 0;
    }
}
