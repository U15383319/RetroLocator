package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.util.ChunkKey;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.gen.layer.IntCache;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Cheap quarter-resolution biome pre-filter for 1.7.10 predictors.
 */
final class CoarseBiomes {

    private static final int REGION = 64;
    private static final int CACHED_REGIONS = 512;
    private static final String BOP_MANAGER = "biomesoplenty.common.world.WorldChunkManagerBOP";

    private static final Map<Integer, LinkedHashMap<Long, BiomeGenBase[]>> REGIONS = new HashMap<>();

    static {
        Predictions.onClearCaches(CoarseBiomes::clear);
    }

    private CoarseBiomes() {
    }

    private static synchronized void clear() {
        REGIONS.clear();
    }

    static boolean mayBe(WorldServer world, int x, int z, Predicate<BiomeGenBase> test) {
        WorldChunkManager manager = world.getWorldChunkManager();
        if (manager.getClass() != WorldChunkManager.class && !BOP_MANAGER.equals(manager.getClass().getName())) {
            return true;
        }
        int cellX = (x - 2) >> 2;
        int cellZ = (z - 2) >> 2;
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                BiomeGenBase biome = cell(world, manager, cellX + dx, cellZ + dz);
                if (biome != null && test.test(biome)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static synchronized BiomeGenBase cell(WorldServer world, WorldChunkManager manager, int cellX, int cellZ) {
        LinkedHashMap<Long, BiomeGenBase[]> regions = REGIONS.computeIfAbsent(world.provider.dimensionId,
                k -> new LinkedHashMap<Long, BiomeGenBase[]>(16, 0.75F, true) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<Long, BiomeGenBase[]> eldest) {
                        return size() > CACHED_REGIONS;
                    }
                });
        int regionX = Math.floorDiv(cellX, REGION);
        int regionZ = Math.floorDiv(cellZ, REGION);
        BiomeGenBase[] biomes = regions.computeIfAbsent(ChunkKey.asLong(regionX, regionZ), k -> {
            IntCache.resetIntCache();
            BiomeGenBase[] data = manager.getBiomesForGeneration(null, regionX * REGION, regionZ * REGION, REGION, REGION);
            IntCache.resetIntCache();
            return data;
        });
        return biomes[(cellZ - regionZ * REGION) * REGION + cellX - regionX * REGION];
    }

}
