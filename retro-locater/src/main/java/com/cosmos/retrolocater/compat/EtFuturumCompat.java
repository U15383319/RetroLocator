package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.IStructureLocator;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.compat.prediction.ForgeChunkRandom;
import com.cosmos.retrolocater.compat.prediction.Prediction;
import com.cosmos.retrolocater.compat.prediction.Predictions;
import com.cosmos.retrolocater.compat.prediction.Reflect;
import com.cosmos.retrolocater.compat.prediction.ReplayRandom;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.util.ChunkStatus;
import cpw.mods.fml.common.Loader;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.Random;

/**
 * Et Futurum Requiem (1.7.10):
 * 1. Ocean Monuments (etfuturum:ocean_monument): exact O(rings^2) scan of OceanMonument#canSpawnAt
 *    on the vanilla 1.8 spacing=32, separation=5, salt=10387313 grid.
 * 2. Amethyst Geodes (etfuturum:WorldGenGeode): replays EtFuturumWorldGenerator's first RNG rolls
 *    using ForgeChunkRandom.
 */
public final class EtFuturumCompat {

    private static final String MOD_ID = "etfuturum";
    public static final String MONUMENT_ID = "etfuturum:ocean_monument";
    public static final String GEODE_ID = "etfuturum:WorldGenGeode";

    private EtFuturumCompat() {
    }

    public static void init() {
        if (!Loader.isModLoaded(MOD_ID)) {
            return;
        }
        registerOceanMonument();
        if (RetroLocaterConfig.compat.predictStructures) {
            registerAmethystGeode();
        }
    }

    private static void registerOceanMonument() {
        try {
            Class<?> monumentClass = Class.forName("ganymedes01.etfuturum.world.structure.OceanMonument");
            Method canSpawnAt = monumentClass.getMethod("canSpawnAt", World.class, int.class, int.class);
            Reflect configWorld = Reflect.statics("ganymedes01.etfuturum.configuration.configs.ConfigWorld");

            RetroLocaterAPI.registerLocator(MONUMENT_ID, new IStructureLocator() {
                @Override
                public boolean canGenerateIn(WorldServer world) {
                    try {
                        if (configWorld.has("enableOceanMonuments") && !configWorld.bool("enableOceanMonuments")) {
                            return false;
                        }
                    } catch (ReflectiveOperationException ignored) {
                    }
                    return world.provider.dimensionId == 0 && world.getWorldInfo().getTerrainType() != WorldType.FLAT;
                }

                @Nullable
                @Override
                public BlockPos locate(WorldServer world, BlockPos origin, boolean findUnexplored) {
                    if (!canGenerateIn(world)) {
                        return null;
                    }
                    boolean onlyGenerated = SearchPolicy.exactOnlyGenerated();
                    int spacing = 32;
                    int separation = 5;
                    int range = spacing - separation;
                    int originCellX = Math.floorDiv(origin.getX() >> 4, spacing);
                    int originCellZ = Math.floorDiv(origin.getZ() >> 4, spacing);
                    int maxRing = Math.max(16, RetroLocaterConfig.compat.predictionSearchRadius / (spacing * 16) + 2);
                    BlockPos best = null;
                    long bestDistSq = Long.MAX_VALUE;
                    for (int ring = 0; ring <= maxRing; ring++) {
                        long minRingBlocks = Math.max(0L, (long) (ring - 1) * spacing * 16L);
                        if (minRingBlocks * minRingBlocks > bestDistSq) {
                            break;
                        }
                        for (int dx = -ring; dx <= ring; dx++) {
                            boolean onX = dx == -ring || dx == ring;
                            for (int dz = -ring; dz <= ring; dz++) {
                                if (!onX && dz != -ring && dz != ring) {
                                    continue;
                                }
                                int cellX = originCellX + dx;
                                int cellZ = originCellZ + dz;
                                Random rand = world.setRandomSeed(cellX, cellZ, 10387313);
                                int chunkX = cellX * spacing + (rand.nextInt(range) + rand.nextInt(range)) / 2;
                                int chunkZ = cellZ * spacing + (rand.nextInt(range) + rand.nextInt(range)) / 2;
                                if (findUnexplored && ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)
                                        || onlyGenerated && !ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)) {
                                    continue;
                                }
                                try {
                                    if ((Boolean) canSpawnAt.invoke(null, world, chunkX, chunkZ)) {
                                        BlockPos pos = new BlockPos((chunkX << 4) + 8, 50, (chunkZ << 4) + 8);
                                        if (SearchPolicy.isExcluded(pos)) {
                                            continue;
                                        }
                                        long bx = (long) pos.getX() - origin.getX();
                                        long bz = (long) pos.getZ() - origin.getZ();
                                        long distSq = bx * bx + bz * bz;
                                        if (distSq < bestDistSq) {
                                            bestDistSq = distSq;
                                            best = pos;
                                        }
                                    }
                                } catch (ReflectiveOperationException e) {
                                    return best;
                                }
                            }
                        }
                    }
                    return best;
                }
            });
            RetroLocater.LOGGER.info("Et Futurum Requiem Ocean Monuments can be located from seed");
        } catch (ReflectiveOperationException | LinkageError e) {
            RetroLocater.LOGGER.debug("Et Futurum Requiem OceanMonument compat skipped", e);
        }
    }

    private static void registerAmethystGeode() {
        try {
            Reflect configWorld = Reflect.statics("ganymedes01.etfuturum.configuration.configs.ConfigWorld");
            if (!configWorld.has("enableAmethystGeodes") || !configWorld.has("amethystRarity")) {
                return;
            }
            Predictions.define(GEODE_ID)
                    .reliability(Reliability.HIGH)
                    .matchDistance(24)
                    .testedWith(MOD_ID, "2.6.2")
                    .logic("db998f4432973321", "ganymedes01.etfuturum.world.EtFuturumWorldGenerator#generate")
                    // 2.6.66-GTNH (GTNH 2.9.2): amethyst geode block (bytecode offsets 0..124) is identical to 2.6.2; only later ore/worldgen features changed
                    .sameLogicAs("2df7fb4c76c615ff")
                    .possibleIn(world -> canGenerateGeodeIn(configWorld, world))
                    .register((world, chunkX, chunkZ) -> {
                        if (!canGenerateGeodeIn(configWorld, world)) {
                            return Prediction.NONE;
                        }
                        try {
                            int rarity = configWorld.integer("amethystRarity");
                            if (rarity <= 0) {
                                return Prediction.NONE;
                            }
                            ReplayRandom rand = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
                            int x = (chunkX << 4) + rand.nextInt(16) + 8;
                            int z = (chunkZ << 4) + rand.nextInt(16) + 8;
                            if (rarity == 1 || rand.nextInt(rarity) == 0) {
                                int maxY = configWorld.has("amethystMaxY") ? configWorld.integer("amethystMaxY") : 46;
                                int y = maxY > 10 ? 5 + rand.nextInt(maxY - 10 + 1) : 24;
                                return Prediction.at(new BlockPos(x, y, z));
                            }
                        } catch (ReflectiveOperationException ignored) {
                        }
                        return Prediction.NONE;
                    });
        } catch (ReflectiveOperationException | LinkageError e) {
            RetroLocater.LOGGER.debug("Et Futurum Requiem Amethyst Geode predictor skipped", e);
        }
    }

    private static boolean canGenerateGeodeIn(Reflect configWorld, WorldServer world) {
        try {
            if (!configWorld.bool("enableAmethystGeodes")) {
                return false;
            }
            if (world.getWorldInfo().getTerrainType() == WorldType.FLAT
                    && !world.getWorldInfo().getGeneratorOptions().contains("decoration")) {
                return false;
            }
            int[] list = configWorld.ints("amethystDimensionBlacklist");
            boolean asWhitelist = configWorld.bool("amethystDimensionBlacklistAsWhitelist");
            int dim = world.provider.dimensionId;
            boolean contains = false;
            if (list != null) {
                for (int d : list) {
                    if (d == dim) {
                        contains = true;
                        break;
                    }
                }
            }
            return contains == asWhitelist;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

}
