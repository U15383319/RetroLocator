package com.cosmos.retrolocater.compat.prediction;

import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * A cheap first look at the biomes, for skipping chunks where a structure's biome can't be. The biome generator
 * works at a quarter of the block resolution and only zooms in at the very end; fetched a region at a time, that
 * quarter-resolution map costs a fraction of looking up single blocks. The final zoom (GenLayerVoronoiZoom) gives
 * every block the biome of one of the four quarter-resolution cells around it, so if none of those four allows the
 * structure, the block can't either.
 */
final class CoarseBiomes {

    /**
     * Cells per region side: 64 cells are 256 blocks, 16 by 16 chunks
     */
    private static final int REGION = 64;
    private static final int CACHED_REGIONS = 512;
    private static final String BOP_PROVIDER = "biomesoplenty.common.world.BiomeProviderBOP";

    private static final Map<Integer, LinkedHashMap<Long, Biome[]>> REGIONS = new HashMap<>();

    static {
        Predictions.onClearCaches(CoarseBiomes::clear);
    }

    private CoarseBiomes() {
    }

    private static synchronized void clear() {
        REGIONS.clear();
    }

    /**
     * Whether the block may have a biome the test accepts. True whenever this can't be told cheaply, e.g. for
     * biome providers that might zoom differently.
     */
    static boolean mayBe(WorldServer world, int x, int z, Predicate<Biome> test) {
        BiomeProvider provider = world.getBiomeProvider();
        if (provider.getClass() != BiomeProvider.class && !BOP_PROVIDER.equals(provider.getClass().getName())) {
            return true;
        }
        int cellX = (x - 2) >> 2;
        int cellZ = (z - 2) >> 2;
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                if (test.test(cell(world, provider, cellX + dx, cellZ + dz))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static synchronized Biome cell(WorldServer world, BiomeProvider provider, int cellX, int cellZ) {
        LinkedHashMap<Long, Biome[]> regions = REGIONS.computeIfAbsent(world.provider.getDimension(), k -> new LinkedHashMap<Long, Biome[]>(16, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, Biome[]> eldest) {
                return size() > CACHED_REGIONS;
            }
        });
        int regionX = Math.floorDiv(cellX, REGION);
        int regionZ = Math.floorDiv(cellZ, REGION);
        Biome[] biomes = regions.computeIfAbsent(ChunkPos.asLong(regionX, regionZ),
                k -> provider.getBiomesForGeneration(null, regionX * REGION, regionZ * REGION, REGION, REGION));
        return biomes[(cellZ - regionZ * REGION) * REGION + cellX - regionX * REGION];
    }

}
