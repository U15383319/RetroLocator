package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.util.ModOwnerLookup;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.gen.layer.IntCache;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.TreeSet;

/**
 * Finds the nearest biome in 1.7.10 using WorldChunkManager#getBiomesForGeneration at quarter resolution
 * (1 cell = 4x4 blocks), resetting IntCache around each tile sample for modded WorldChunkManager safety.
 */
public final class BiomeLocator {

    private static final int TILE = 64;
    private static final int CHUNKS_PER_TILE = TILE >> 2;
    private static final int[][] CARDINAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] NEIGHBORS_8 = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    interface TileSampler {
        void markMatches(int cellX0, int cellZ0, boolean[] matches);
    }

    private static volatile BiomeIndex biomeIndex;

    private BiomeLocator() {
    }

    private static BiomeIndex getBiomeIndex() {
        BiomeGenBase[] array = BiomeGenBase.getBiomeGenArray();
        BiomeIndex current = biomeIndex;
        if (current != null && current.sourceArray == array) {
            return current;
        }
        List<BiomeGenBase> list = new ArrayList<>();
        Map<BiomeGenBase, String> idByBiome = new IdentityHashMap<>();
        Map<String, BiomeGenBase> biomeById = new HashMap<>();
        if (array != null) {
            Set<BiomeGenBase> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            for (BiomeGenBase biome : array) {
                if (biome != null && seen.add(biome)) {
                    list.add(biome);
                    String id = computeBiomeId(biome);
                    idByBiome.put(biome, id);
                    biomeById.putIfAbsent(id.toLowerCase(Locale.ROOT), biome);
                }
            }
        }
        BiomeIndex built = new BiomeIndex(array, Collections.unmodifiableList(list), idByBiome, biomeById);
        biomeIndex = built;
        return built;
    }

    private static final class BiomeIndex {
        final BiomeGenBase[] sourceArray;
        final List<BiomeGenBase> all;
        final Map<BiomeGenBase, String> idByBiome;
        final Map<String, BiomeGenBase> biomeById;

        BiomeIndex(BiomeGenBase[] sourceArray, List<BiomeGenBase> all, Map<BiomeGenBase, String> idByBiome, Map<String, BiomeGenBase> biomeById) {
            this.sourceArray = sourceArray;
            this.all = all;
            this.idByBiome = idByBiome;
            this.biomeById = biomeById;
        }
    }

    /**
     * All non-null biomes in BiomeGenBase.getBiomeGenArray() (respects EndlessIDs/NotEnoughIDs expanded arrays).
     */
    public static List<BiomeGenBase> allRegisteredBiomes() {
        return getBiomeIndex().all;
    }

    /**
     * Virtual namespaced id for a 1.7.10 biome, e.g. "minecraft:plains" or "thaumcraft:magical_forest".
     * Preserves the "minecraft" namespace for vanilla biome IDs even when mods like Biomes O' Plenty replace their classes.
     */
    public static String biomeId(BiomeGenBase biome) {
        String cached = getBiomeIndex().idByBiome.get(biome);
        return cached != null ? cached : computeBiomeId(biome);
    }

    private static String computeBiomeId(BiomeGenBase biome) {
        String owner = isVanillaBiomeId(biome.biomeID) ? "minecraft" : ModOwnerLookup.ownerOf(biome.getClass());
        String rawName = displayName(biome);
        String path = rawName == null || rawName.trim().isEmpty()
                ? "biome_" + biome.biomeID
                : rawName.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        return owner + ":" + path;
    }

    private static boolean isVanillaBiomeId(int id) {
        if (id >= 0 && id <= 39) {
            return true;
        }
        return (id >= 129 && id <= 134) || id == 140 || id == 149 || id == 151
                || (id >= 155 && id <= 158) || (id >= 160 && id <= 167);
    }

    @Nullable
    public static String displayName(BiomeGenBase biome) {
        return biome == null ? null : biome.biomeName;
    }

    @Nullable
    public static BiomeGenBase findById(@Nullable String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        return getBiomeIndex().biomeById.get(id.trim().toLowerCase(Locale.ROOT));
    }

    public static List<BiomeGenBase> matchingBiomes(StructureQuery query) {
        List<BiomeGenBase> matches = new ArrayList<>();
        for (BiomeGenBase biome : allRegisteredBiomes()) {
            String id = biomeId(biome);
            String name = displayName(biome);
            if (query.matches(id)
                    || (name != null && query.matches(StructureQuery.toId(ModOwnerLookup.ownerOf(biome.getClass()), name)))
                    || query.matches(String.valueOf(biome.biomeID))) {
                matches.add(biome);
            }
        }
        return matches;
    }

    public static Set<String> biomeIds() {
        Set<String> ids = new TreeSet<>();
        for (BiomeGenBase biome : allRegisteredBiomes()) {
            ids.add(biomeId(biome));
        }
        return ids;
    }

    @Nullable
    public static BlockPos locate(WorldServer world, List<BiomeGenBase> biomes, BlockPos origin, int radius) {
        return locate(world, biomes, origin, radius, Collections.emptyList(), 0, 0);
    }

    @Nullable
    public static BlockPos locate(WorldServer world, List<BiomeGenBase> biomes, BlockPos origin, int radius,
                                  @Nullable Collection<BlockPos> excludedSeeds, int minSpacing, int maxRegionRadius) {
        if (biomes.isEmpty()) {
            return null;
        }
        Set<BiomeGenBase> wanted = Collections.newSetFromMap(new IdentityHashMap<>());
        wanted.addAll(biomes);
        WorldChunkManager manager = world.getWorldChunkManager();
        long start = System.nanoTime();
        BiomeGenBase[][] holder = new BiomeGenBase[][]{new BiomeGenBase[TILE * TILE]};
        TileSampler sampler = (cellX0, cellZ0, matches) -> {
            IntCache.resetIntCache();
            BiomeGenBase[] data = manager.getBiomesForGeneration(holder[0], cellX0, cellZ0, TILE, TILE);
            holder[0] = data;
            for (int i = 0; i < TILE * TILE; i++) {
                matches[i] = data[i] != null && wanted.contains(data[i]);
            }
        };
        int[] bestCell = locateCell(sampler, origin, radius, excludedSeeds, minSpacing, maxRegionRadius);
        IntCache.resetIntCache();
        RetroLocater.LOGGER.debug("Biome search for {} finished in {} ms", biomes.size(), (System.nanoTime() - start) / 1_000_000);
        if (bestCell == null) {
            return null;
        }
        return refine(manager, wanted, bestCell[0], bestCell[1], origin);
    }

    @Nullable
    static int[] locateCell(TileSampler sampler, BlockPos origin, int radius,
                            @Nullable Collection<BlockPos> excludedSeeds, int minSpacing, int maxRegionRadius) {
        boolean[] matches = new boolean[TILE * TILE];
        RegionExclusion exclusion = excludedSeeds != null && !excludedSeeds.isEmpty()
                ? RegionExclusion.build(sampler, matches, excludedSeeds, minSpacing, maxRegionRadius)
                : null;

        int originCellX = origin.getX() >> 2;
        int originCellZ = origin.getZ() >> 2;
        int centerTileX = Math.floorDiv(originCellX, TILE);
        int centerTileZ = Math.floorDiv(originCellZ, TILE);
        int tileBlocks = TILE << 2;
        int maxRing = radius / tileBlocks + 1;

        long bestDistance = Long.MAX_VALUE;
        int bestCellX = 0;
        int bestCellZ = 0;
        long radiusSq = (long) radius * radius;
        for (int ring = 0; ring <= maxRing; ring++) {
            long ringDistance = Math.max(0, (long) (ring - 1) * tileBlocks);
            if (ringDistance * ringDistance > Math.min(bestDistance, radiusSq)) {
                break;
            }
            for (int tileX = centerTileX - ring; tileX <= centerTileX + ring; tileX++) {
                for (int tileZ = centerTileZ - ring; tileZ <= centerTileZ + ring; tileZ++) {
                    if (Math.max(Math.abs(tileX - centerTileX), Math.abs(tileZ - centerTileZ)) != ring) {
                        continue;
                    }
                    int cellX0 = tileX * TILE;
                    int cellZ0 = tileZ * TILE;
                    sampler.markMatches(cellX0, cellZ0, matches);
                    for (int i = 0; i < TILE * TILE; i++) {
                        if (!matches[i]) {
                            continue;
                        }
                        int cellX = cellX0 + (i & 63);
                        int cellZ = cellZ0 + (i >> 6);
                        int x = (cellX << 2) + 2;
                        int z = (cellZ << 2) + 2;
                        if (exclusion != null && exclusion.isExcluded(cellX, cellZ, x, z)) {
                            continue;
                        }
                        long dx = (long) x - origin.getX();
                        long dz = (long) z - origin.getZ();
                        long distance = dx * dx + dz * dz;
                        if (distance < bestDistance && distance <= radiusSq) {
                            bestDistance = distance;
                            bestCellX = cellX;
                            bestCellZ = cellZ;
                        }
                    }
                }
            }
        }
        return bestDistance == Long.MAX_VALUE ? null : new int[]{bestCellX, bestCellZ};
    }

    public static Map<BiomeGenBase, Integer> survey(WorldServer world, BlockPos origin, int radius) {
        WorldChunkManager manager = world.getWorldChunkManager();
        long start = System.nanoTime();
        int minTileX = Math.floorDiv((origin.getX() - radius) >> 2, TILE);
        int maxTileX = Math.floorDiv((origin.getX() + radius) >> 2, TILE);
        int minTileZ = Math.floorDiv((origin.getZ() - radius) >> 2, TILE);
        int maxTileZ = Math.floorDiv((origin.getZ() + radius) >> 2, TILE);
        long radiusSq = (long) radius * radius;

        Map<BiomeGenBase, Long> nearest = new IdentityHashMap<>();
        BiomeGenBase[] buffer = new BiomeGenBase[TILE * TILE];
        for (int tileX = minTileX; tileX <= maxTileX; tileX++) {
            for (int tileZ = minTileZ; tileZ <= maxTileZ; tileZ++) {
                int cellX0 = tileX * TILE;
                int cellZ0 = tileZ * TILE;
                IntCache.resetIntCache();
                buffer = manager.getBiomesForGeneration(buffer, cellX0, cellZ0, TILE, TILE);
                for (int i = 0; i < TILE * TILE; i++) {
                    long dx = ((cellX0 + (i & 63)) << 2) + 2 - origin.getX();
                    long dz = ((cellZ0 + (i >> 6)) << 2) + 2 - origin.getZ();
                    long distance = dx * dx + dz * dz;
                    if (distance <= radiusSq && buffer[i] != null) {
                        nearest.merge(buffer[i], distance, Math::min);
                    }
                }
            }
        }
        IntCache.resetIntCache();
        RetroLocater.LOGGER.debug("Biome survey of {} blocks found {} biomes in {} ms", radius, nearest.size(), (System.nanoTime() - start) / 1_000_000);

        List<Map.Entry<BiomeGenBase, Long>> sorted = new ArrayList<>(nearest.entrySet());
        sorted.sort(Map.Entry.comparingByValue());
        Map<BiomeGenBase, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<BiomeGenBase, Long> entry : sorted) {
            result.put(entry.getKey(), (int) Math.sqrt(entry.getValue()));
        }
        return result;
    }

    private static BlockPos refine(WorldChunkManager manager, Set<BiomeGenBase> wanted, int cellX, int cellZ, BlockPos origin) {
        int x0 = cellX << 2;
        int z0 = cellZ << 2;
        IntCache.resetIntCache();
        BiomeGenBase[] blocks = manager.getBiomeGenAt(null, x0, z0, 4, 4, false);
        IntCache.resetIntCache();
        BlockPos best = new BlockPos(x0 + 2, 64, z0 + 2);
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < 16; i++) {
            if (blocks[i] != null && wanted.contains(blocks[i])) {
                BlockPos pos = new BlockPos(x0 + (i & 3), 64, z0 + (i >> 2));
                long dx = (long) pos.getX() - origin.getX();
                long dz = (long) pos.getZ() - origin.getZ();
                if (dx * dx + dz * dz < bestDistance) {
                    bestDistance = dx * dx + dz * dz;
                    best = pos;
                }
            }
        }
        return best;
    }

    private static final class RegionExclusion {

        private final Set<Long> excludedChunks;
        private final int[] seedXs;
        private final int[] seedZs;
        private final long minSpacingSq;

        private RegionExclusion(Set<Long> excludedChunks, int[] seedXs, int[] seedZs, long minSpacingSq) {
            this.excludedChunks = excludedChunks;
            this.seedXs = seedXs;
            this.seedZs = seedZs;
            this.minSpacingSq = minSpacingSq;
        }

        static RegionExclusion build(TileSampler sampler, boolean[] scratch,
                                     Collection<BlockPos> seeds, int minSpacing, int maxRegionRadius) {
            int count = seeds.size();
            int[] seedXs = new int[count];
            int[] seedZs = new int[count];
            int idx = 0;
            for (BlockPos seed : seeds) {
                seedXs[idx] = seed.getX();
                seedZs[idx] = seed.getZ();
                idx++;
            }
            long clampedSpacing = Math.max(0, minSpacing);
            long minSpacingSq = clampedSpacing * clampedSpacing;
            long clampedRegion = Math.max(0, maxRegionRadius);
            long maxRegionSq = clampedRegion * clampedRegion;

            Set<Long> excludedChunks = new HashSet<>();
            if (clampedRegion > 0) {
                Map<Long, long[]> tileMasks = new HashMap<>();
                Queue<Long> queue = new ArrayDeque<>();
                for (int i = 0; i < count; i++) {
                    int sx = seedXs[i];
                    int sz = seedZs[i];
                    int seedChunkX = sx >> 4;
                    int seedChunkZ = sz >> 4;
                    if (hasBiomeInChunk(sampler, scratch, tileMasks, seedChunkX, seedChunkZ)) {
                        long seedKey = pack(seedChunkX, seedChunkZ);
                        if (excludedChunks.add(seedKey)) {
                            queue.add(seedKey);
                        }
                    } else {
                        for (int[] dir : NEIGHBORS_8) {
                            int nx = seedChunkX + dir[0];
                            int nz = seedChunkZ + dir[1];
                            if (hasBiomeInChunk(sampler, scratch, tileMasks, nx, nz)) {
                                long key = pack(nx, nz);
                                if (excludedChunks.add(key)) {
                                    queue.add(key);
                                }
                            }
                        }
                    }
                    while (!queue.isEmpty()) {
                        long current = queue.poll();
                        int cx = unpackX(current);
                        int cz = unpackZ(current);
                        for (int[] dir : CARDINAL) {
                            int nx = cx + dir[0];
                            int nz = cz + dir[1];
                            long key = pack(nx, nz);
                            if (excludedChunks.contains(key)) {
                                continue;
                            }
                            long dx = ((long) nx << 4) + 8 - sx;
                            long dz = ((long) nz << 4) + 8 - sz;
                            if (dx * dx + dz * dz > maxRegionSq) {
                                continue;
                            }
                            if (hasBiomeInChunk(sampler, scratch, tileMasks, nx, nz)) {
                                excludedChunks.add(key);
                                queue.add(key);
                            }
                        }
                    }
                }
            }
            return new RegionExclusion(excludedChunks, seedXs, seedZs, minSpacingSq);
        }

        private static boolean hasBiomeInChunk(TileSampler sampler, boolean[] scratch,
                                               Map<Long, long[]> tileMasks, int chunkX, int chunkZ) {
            int tileX = Math.floorDiv(chunkX, CHUNKS_PER_TILE);
            int tileZ = Math.floorDiv(chunkZ, CHUNKS_PER_TILE);
            long tileKey = pack(tileX, tileZ);
            long[] bits = tileMasks.get(tileKey);
            if (bits == null) {
                bits = new long[4];
                sampler.markMatches(tileX * TILE, tileZ * TILE, scratch);
                for (int i = 0; i < TILE * TILE; i++) {
                    if (scratch[i]) {
                        int localChunkIdx = (((i >> 6) >> 2) << 4) | ((i & 63) >> 2);
                        bits[localChunkIdx >> 6] |= 1L << (localChunkIdx & 63);
                    }
                }
                tileMasks.put(tileKey, bits);
            }
            int lx = Math.floorMod(chunkX, CHUNKS_PER_TILE);
            int lz = Math.floorMod(chunkZ, CHUNKS_PER_TILE);
            int idx = (lz << 4) | lx;
            return (bits[idx >> 6] & (1L << (idx & 63))) != 0;
        }

        boolean isExcluded(int cellX, int cellZ, int x, int z) {
            if (excludedChunks.contains(pack(cellX >> 2, cellZ >> 2))) {
                return true;
            }
            if (minSpacingSq > 0) {
                for (int i = 0; i < seedXs.length; i++) {
                    long dx = (long) x - seedXs[i];
                    long dz = (long) z - seedZs[i];
                    if (dx * dx + dz * dz <= minSpacingSq) {
                        return true;
                    }
                }
            }
            return false;
        }

        private static long pack(int x, int z) {
            return ((long) x << 32) | (z & 0xFFFFFFFFL);
        }

        private static int unpackX(long packed) {
            return (int) (packed >> 32);
        }

        private static int unpackZ(long packed) {
            return (int) packed;
        }

    }

}
