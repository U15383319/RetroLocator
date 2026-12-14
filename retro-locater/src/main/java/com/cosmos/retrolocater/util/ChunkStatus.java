package com.cosmos.retrolocater.util;

import com.cosmos.retrolocater.mixin.AnvilChunkLoaderAccessor;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.RegionFileCache;
import net.minecraft.world.gen.ChunkProviderServer;

import javax.annotation.Nullable;
import java.io.File;

/**
 * 1.7.10 chunk helpers replacing 1.12.2's World#isChunkGeneratedAt and ChunkProviderServer#getLoadedChunk.
 * Avoids calling 1.7.10 AnvilChunkLoader#chunkExists on missing region files because RegionFileCache#createOrLoadRegionFile
 * would otherwise create empty 8KB .mca files on disk for every queried region.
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
     * Whether a chunk is currently loaded, pending save, or already saved on disk, without generating chunks
     * or creating empty region files.
     */
    public static boolean isChunkGenerated(World world, int chunkX, int chunkZ) {
        if (isChunkLoaded(world, chunkX, chunkZ)) {
            return true;
        }
        if (world instanceof WorldServer) {
            ChunkProviderServer serverProvider = ((WorldServer) world).theChunkProviderServer;
            if (serverProvider != null && serverProvider.currentChunkLoader instanceof AnvilChunkLoader) {
                AnvilChunkLoader loader = (AnvilChunkLoader) serverProvider.currentChunkLoader;
                AnvilChunkLoaderAccessor accessor = (AnvilChunkLoaderAccessor) loader;
                synchronized (accessor.retrolocater$getSyncLock()) {
                    if (accessor.retrolocater$getPendingChunks().contains(new ChunkCoordIntPair(chunkX, chunkZ))) {
                        return true;
                    }
                }
                File regionDir = new File(loader.chunkSaveLocation, "region");
                File regionFile = new File(regionDir, "r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca");
                if (!regionFile.exists()) {
                    return false;
                }
                return RegionFileCache.createOrLoadRegionFile(loader.chunkSaveLocation, chunkX, chunkZ)
                        .chunkExists(chunkX & 31, chunkZ & 31);
            }
        }
        return false;
    }

}
