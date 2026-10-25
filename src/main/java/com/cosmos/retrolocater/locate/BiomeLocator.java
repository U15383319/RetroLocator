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
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

    @Nullable
    private static Field biomeNameField;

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
        if (biomes.isEmpty()) {
            return null;
        }
        Set<Biome> wanted = Collections.newSetFromMap(new IdentityHashMap<>());
        wanted.addAll(biomes);
        BiomeProvider provider = world.getBiomeProvider();

        long start = System.nanoTime();
        int originCellX = origin.getX() >> 2;
        int originCellZ = origin.getZ() >> 2;
        int centerTileX = Math.floorDiv(originCellX, TILE);
        int centerTileZ = Math.floorDiv(originCellZ, TILE);
        int tileBlocks = TILE << 2;
        int maxRing = radius / tileBlocks + 1;

        Biome[] buffer = new Biome[TILE * TILE];
        long bestDistance = Long.MAX_VALUE;
        int bestCellX = 0;
        int bestCellZ = 0;
        long radiusSq = (long) radius * radius;
        int tiles = 0;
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
                    tiles++;
                    int cellX0 = tileX * TILE;
                    int cellZ0 = tileZ * TILE;
                    buffer = provider.getBiomesForGeneration(buffer, cellX0, cellZ0, TILE, TILE);
                    for (int i = 0; i < TILE * TILE; i++) {
                        if (!wanted.contains(buffer[i])) {
                            continue;
                        }
                        int cellX = cellX0 + i % TILE;
                        int cellZ = cellZ0 + i / TILE;
                        long dx = (cellX << 2) + 2 - origin.getX();
                        long dz = (cellZ << 2) + 2 - origin.getZ();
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
        RetroLocater.LOGGER.debug("Biome search for {} read {} tiles in {} ms", biomes, tiles, (System.nanoTime() - start) / 1_000_000);
        if (bestDistance == Long.MAX_VALUE) {
            return null;
        }
        return refine(provider, wanted, bestCellX, bestCellZ, origin);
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
