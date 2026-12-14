package com.cosmos.retrolocater.util;

import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.gen.ChunkProviderServer;

import javax.annotation.Nullable;

/**
 * 1.7.10 chunk helpers replacing 1.12.2's World#isChunkGeneratedAt and ChunkProviderServer#getLoadedChunk.
 */
public final class ChunkStatus {

    private ChunkStatus() {
    }

    @Nullable
    public static Chunk getLoadedChunk(World world, int chunkX, int chunkZ) {
        IChunkProvider provider = world.getChunkProvider();
        if (provider instanceof ChunkProviderServer) {
            return (Chunk) ((ChunkProviderServer) provider).loadedChunkHashMap.getValueByKey(ChunkCoordIntPair.chunkXZ2Int(chunkX, chunkZ));
        }
        return provider.chunkExists(chunkX, chunkZ) ? provider.provideChunk(chunkX, chunkZ) : null;
    }

    public static boolean isChunkLoaded(World world, int chunkX, int chunkZ) {
        return getLoadedChunk(world, chunkX, chunkZ) != null;
    }

    /**
     * Whether a chunk is currently loaded or already saved on disk, without generating or loading it.
     */
    public static boolean isChunkGenerated(World world, int chunkX, int chunkZ) {
        if (isChunkLoaded(world, chunkX, chunkZ)) {
            return true;
        }
        if (world instanceof WorldServer) {
            ChunkProviderServer serverProvider = ((WorldServer) world).theChunkProviderServer;
            if (serverProvider != null && serverProvider.currentChunkLoader instanceof AnvilChunkLoader) {
                return ((AnvilChunkLoader) serverProvider.currentChunkLoader).chunkExists(world, chunkX, chunkZ);
            }
        }
        return false;
    }

}
