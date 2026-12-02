package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.RetroLocater;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.TreeSet;

/**
 * Finds the nearest biome by asking the dimension's BiomeProvider, which computes biomes from the seed without
 * generating chunks, so unexplored areas are searched too. Works for modded biomes, and in dimensions with their
 * own provider, because chunk generators get their biomes from the same provider.
 * <p>
 * The world is read in square tiles at quarter resolution (one biome per 4x4 blocks), the resolution vanilla
 * generates biomes at before zooming in, in rings around the origin until no closer match is possible.
 */
public final class BiomeLocator {

    /**
     * Tile edge in quarter-resolution cells (256 blocks)
     */
    private static final int TILE = 64;
    /**
     * Chunk-resolution cells per tile along one edge (16 chunks = 256 blocks)
     */
    private static final int CHUNKS_PER_TILE = TILE >> 2;
    private static final int[][] CARDINAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] NEIGHBORS_8 = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    @Nullable
    private static Field biomeNameField;

    /**
     * Marks which quarter-resolution cells of a {@code TILE x TILE} tile belong to the target biome(s).
     */
    interface TileSampler {
        void markMatches(int cellX0, int cellZ0, boolean[] matches);
    }

    private BiomeLocator() {
    }

    /**
     * Registered biomes the query matches by registry name ("biomesoplenty:lavender_fields", "lavender_fields")
     * or by display name ("Lavender Fields", spaces as underscores).
     */
    public static List<Biome> matchingBiomes(StructureQuery query) {
        List<Biome> biomes = new ArrayList<>();
        for (Biome biome : ForgeRegistries.BIOMES.getValuesCollection()) {
            ResourceLocation id = biome.getRegistryName();
            if (id == null) {
                continue;
            }
            String displayName = displayName(biome);
            if (query.matches(id.toString()) || displayName != null && query.matches(StructureQuery.toId(id.getNamespace(), displayName))) {
                biomes.add(biome);
            }
        }
        return biomes;
    }

    /**
     * Registry names of every biome, for tab completion
     */
    public static Set<String> biomeIds() {
        Set<String> ids = new TreeSet<>();
        for (ResourceLocation id : ForgeRegistries.BIOMES.getKeys()) {
            ids.add(id.toString());
        }
        return ids;
    }

    /**
     * @return the nearest block (horizontally) in one of the biomes, or null if there is none within the radius
     */
    @Nullable
    public static BlockPos locate(WorldServer world, List<Biome> biomes, BlockPos origin, int radius) {
        return locate(world, biomes, origin, radius, Collections.emptyList(), 0, 0);
    }

    /**
     * Finds the nearest block in one of {@code biomes}, skipping the connected biome regions around
     * {@code excludedSeeds} (up to {@code maxRegionRadius} blocks from each seed) and any position within
     * {@code minSpacing} blocks horizontally of a seed.
     */
    @Nullable
    public static BlockPos locate(WorldServer world, List<Biome> biomes, BlockPos origin, int radius,
                                  @Nullable Collection<BlockPos> excludedSeeds, int minSpacing, int maxRegionRadius) {
        if (biomes.isEmpty()) {
            return null;
        }
        Set<Biome> wanted = Collections.newSetFromMap(new IdentityHashMap<>());
        wanted.addAll(biomes);
        BiomeProvider provider = world.getBiomeProvider();
        long start = System.nanoTime();
        Biome[][] holder = new Biome[][]{new Biome[TILE * TILE]};
        TileSampler sampler = (cellX0, cellZ0, matches) -> {
            Biome[] data = provider.getBiomesForGeneration(holder[0], cellX0, cellZ0, TILE, TILE);
            holder[0] = data;
            for (int i = 0; i < TILE * TILE; i++) {
                matches[i] = wanted.contains(data[i]);
            }
        };
        int[] bestCell = locateCell(sampler, origin, radius, excludedSeeds, minSpacing, maxRegionRadius);
        RetroLocater.LOGGER.debug("Biome search for {} finished in {} ms", biomes, (System.nanoTime() - start) / 1_000_000);
        if (bestCell == null) {
            return null;
        }
        return refine(provider, wanted, bestCell[0], bestCell[1], origin);
    }

    /**
     * Core quarter-resolution search separated from {@link BiomeProvider} for unit testing.
     *
     * @return {@code {cellX, cellZ}} of the nearest matching non-excluded quarter-resolution cell, or null if none
     */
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
            // Every cell in this ring is at least this far away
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

    /**
     * Excludes connected chunk-resolution patches of the target biome around each visited seed (bounded by
     * {@code maxRegionRadius}) plus a horizontal {@code minSpacing} buffer around every seed.
     */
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

    /**
     * Every biome within the radius and the horizontal distance to its nearest cell, nearest biome first.
     * There is no general way to ask a dimension which biomes it can generate, so this samples the area around
     * the origin instead: biomes rarer than the radius can miss.
     */
    public static Map<Biome, Integer> survey(WorldServer world, BlockPos origin, int radius) {
        BiomeProvider provider = world.getBiomeProvider();
        long start = System.nanoTime();
        int minTileX = Math.floorDiv((origin.getX() - radius) >> 2, TILE);
        int maxTileX = Math.floorDiv((origin.getX() + radius) >> 2, TILE);
        int minTileZ = Math.floorDiv((origin.getZ() - radius) >> 2, TILE);
        int maxTileZ = Math.floorDiv((origin.getZ() + radius) >> 2, TILE);
        long radiusSq = (long) radius * radius;

        Map<Biome, Long> nearest = new IdentityHashMap<>();
        Biome[] buffer = new Biome[TILE * TILE];
        for (int tileX = minTileX; tileX <= maxTileX; tileX++) {
            for (int tileZ = minTileZ; tileZ <= maxTileZ; tileZ++) {
                int cellX0 = tileX * TILE;
                int cellZ0 = tileZ * TILE;
                buffer = provider.getBiomesForGeneration(buffer, cellX0, cellZ0, TILE, TILE);
                for (int i = 0; i < TILE * TILE; i++) {
                    long dx = ((cellX0 + i % TILE) << 2) + 2 - origin.getX();
                    long dz = ((cellZ0 + i / TILE) << 2) + 2 - origin.getZ();
                    long distance = dx * dx + dz * dz;
                    if (distance <= radiusSq && buffer[i] != null) {
                        nearest.merge(buffer[i], distance, Math::min);
                    }
                }
            }
        }
        RetroLocater.LOGGER.debug("Biome survey of {} blocks found {} biomes in {} ms", radius, nearest.size(), (System.nanoTime() - start) / 1_000_000);

        List<Map.Entry<Biome, Long>> sorted = new ArrayList<>(nearest.entrySet());
        sorted.sort(Map.Entry.comparingByValue());
        Map<Biome, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<Biome, Long> entry : sorted) {
            result.put(entry.getKey(), (int) Math.sqrt(entry.getValue()));
        }
        return result;
    }

    /**
     * Quarter resolution is only approximate at biome edges: pick the closest block of the 4x4 cell that really
     * has the biome at full resolution, or the cell's center if none does.
     */
    private static BlockPos refine(BiomeProvider provider, Set<Biome> wanted, int cellX, int cellZ, BlockPos origin) {
        int x0 = cellX << 2;
        int z0 = cellZ << 2;
        Biome[] blocks = provider.getBiomes(null, x0, z0, 4, 4, false);
        BlockPos best = new BlockPos(x0 + 2, 64, z0 + 2);
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < 16; i++) {
            if (wanted.contains(blocks[i])) {
                BlockPos pos = new BlockPos(x0 + (i & 3), 64, z0 + (i >> 2));
                long dx = pos.getX() - origin.getX();
                long dz = pos.getZ() - origin.getZ();
                if (dx * dx + dz * dz < bestDistance) {
                    bestDistance = dx * dx + dz * dz;
                    best = pos;
                }
            }
        }
        return best;
    }

    /**
     * Biome#getBiomeName only exists on the client
     */
    @Nullable
    public static String displayName(Biome biome) {
        try {
            if (biomeNameField == null) {
                biomeNameField = ReflectionHelper.findField(Biome.class, "biomeName", "field_76791_y");
            }
            Object name = biomeNameField.get(biome);
            return name instanceof String ? (String) name : null;
        } catch (Exception e) {
            return null;
        }
    }

}
