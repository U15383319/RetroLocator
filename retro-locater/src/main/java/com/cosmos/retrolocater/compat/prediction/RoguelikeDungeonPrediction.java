package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Roguelike Dungeons (1.7.10, modid "Roguelike"): replays greymerk.roguelike.dungeon.Dungeon#canSpawnInChunk
 * and generateNear (50 random spots at 40..100 blocks around chunkX*16+4, chunkZ*16+4 on ForgeChunkRandom,
 * rejecting RIVER/BEACH/MUSHROOM/OCEAN biomes). Handles both 1.7.10 builds with and without SPAWNCHANCE/DIMENSIONWL/DIMENSIONBL.
 */
public final class RoguelikeDungeonPrediction implements ChunkPredictor {

    public static final String ID = "Roguelike:DungeonGenerator";

    private static final String TESTED_LOGIC = "b6c172c03b27804d";
    private static final String[] TESTED_METHODS = {
            "greymerk.roguelike.DungeonGenerator#generate",
            "greymerk.roguelike.dungeon.Dungeon#spawnInChunk",
            "greymerk.roguelike.dungeon.Dungeon#canSpawnInChunk",
            "greymerk.roguelike.dungeon.Dungeon#generateNear",
            "greymerk.roguelike.dungeon.Dungeon#getNearbyCoord",
            "greymerk.roguelike.dungeon.Dungeon#validLocation"
    };

    private static final int ATTEMPTS = 50;
    private static final int MIN_DISTANCE = 40;
    private static final int MAX_DISTANCE = 100;
    private static final int DUNGEON_SIZE = 40;
    private static final Type[] INVALID_BIOMES = {Type.RIVER, Type.BEACH, Type.MUSHROOM, Type.OCEAN};

    private final Method getBoolean;
    private final Method getInt;
    @Nullable
    private final Method getDouble;
    @Nullable
    private final Method getIntList;
    private final Class<? extends Enum> options;
    private volatile Settings settings;
    private volatile long settingsTime;

    @SuppressWarnings("unchecked")
    private RoguelikeDungeonPrediction() throws ReflectiveOperationException {
        Class<?> config = Class.forName("greymerk.roguelike.config.RogueConfig");
        options = (Class<? extends Enum>) config;
        getBoolean = config.getMethod("getBoolean", config);
        getInt = config.getMethod("getInt", config);
        getDouble = optionalMethod(config, "getDouble", config);
        getIntList = optionalMethod(config, "getIntList", config);
        settings = new Settings(this);
        settingsTime = System.currentTimeMillis();
    }

    @Nullable
    private static Method optionalMethod(Class<?> owner, String name, Class<?>... params) {
        try {
            return owner.getMethod(name, params);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    public static void register() {
        try {
            RoguelikeDungeonPrediction dungeons = new RoguelikeDungeonPrediction();
            Predictions.define(ID)
                    .matchDistance(180)
                    .reach(MAX_DISTANCE)
                    .reliability(Reliability.HIGH)
                    .testedWith("Roguelike", "1.5.0")
                    .logic(TESTED_LOGIC, TESTED_METHODS)
                    // Roguelike Dungeons Continuation 1.5.5: same grid/attempts/RNG, only validLocation dropped unused Random param
                    .sameLogicAs("d8212466c8cffc80")
                    .possibleIn(dungeons::canGenerateIn)
                    .register(dungeons);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Roguelike Dungeons", e);
        }
    }

    private boolean canGenerateIn(WorldServer world) {
        Settings s = settings();
        int dimension = world.provider.dimensionId;
        if (!s.naturalSpawn) {
            return false;
        }
        if (s.blacklist.contains(dimension) || (!s.whitelist.isEmpty() && !s.whitelist.contains(dimension))) {
            return false;
        }
        // Standard 1.7.10 Roguelike without dimension lists generates in Overworld (0) only unless configured
        if (s.whitelist.isEmpty() && s.blacklist.isEmpty() && dimension != 0) {
            return false;
        }
        return Predictions.mayHaveBiome(world, RoguelikeDungeonPrediction::isValidBiome);
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        Settings s = settings();
        if (!canGenerateIn(world) || !isVillageChunk(world, chunkX, chunkZ, s.frequency)) {
            return Prediction.NONE;
        }
        if (s.hasSpawnChance && !(new Random(Objects.hash(chunkX, chunkZ, 31)).nextFloat() < s.chance)) {
            return Prediction.NONE;
        }
        int x = chunkX * 16 + 4;
        int z = chunkZ * 16 + 4;
        ReplayRandom random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
        for (int i = 0; i < ATTEMPTS; i++) {
            int distance = MIN_DISTANCE + random.nextInt(MAX_DISTANCE - MIN_DISTANCE);
            double angle = random.nextDouble() * 2.0 * Math.PI;
            BlockPos spot = new BlockPos(x + (int) (Math.cos(angle) * distance), 64, z + (int) (Math.sin(angle) * distance));
            if (isValidBiome(Predictions.biomeAt(world, spot.getX(), spot.getZ()))) {
                return Prediction.near(spot, new BlockPos(x, 64, z));
            }
        }
        return Prediction.NONE;
    }

    private static boolean isValidBiome(BiomeGenBase biome) {
        if (biome == null) {
            return false;
        }
        Type[] types = BiomeDictionary.getTypesForBiome(biome);
        for (Type invalid : INVALID_BIOMES) {
            for (Type t : types) {
                if (t == invalid) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isVillageChunk(WorldServer world, int chunkX, int chunkZ, int frequency) {
        int min = Math.max(2, 8 * frequency / 10);
        int max = Math.max(8, 32 * frequency / 10);
        if (max - min <= 0) {
            return false;
        }
        int cellX = (chunkX < 0 ? chunkX - (max - 1) : chunkX) / max;
        int cellZ = (chunkZ < 0 ? chunkZ - (max - 1) : chunkZ) / max;
        Random random = new ReplayRandom(cellX * 341873128712L + cellZ * 132897987541L + world.getSeed() + 10387312);
        return chunkX == cellX * max + random.nextInt(max - min) && chunkZ == cellZ * max + random.nextInt(max - min);
    }

    private Settings settings() {
        if (System.currentTimeMillis() - settingsTime > 1000) {
            try {
                settings = new Settings(this);
            } catch (ReflectiveOperationException ignored) {
            }
            settingsTime = System.currentTimeMillis();
        }
        return settings;
    }

    private static final class Settings {

        final boolean naturalSpawn;
        final int frequency;
        final boolean hasSpawnChance;
        final double chance;
        final List<?> whitelist;
        final List<?> blacklist;

        Settings(RoguelikeDungeonPrediction p) throws ReflectiveOperationException {
            naturalSpawn = (Boolean) p.getBoolean.invoke(null, option(p, "DONATURALSPAWN"));
            frequency = (Integer) p.getInt.invoke(null, option(p, "SPAWNFREQUENCY"));
            Object chanceOpt = optionalOption(p, "SPAWNCHANCE");
            if (chanceOpt != null && p.getDouble != null) {
                hasSpawnChance = true;
                chance = (Double) p.getDouble.invoke(null, chanceOpt);
            } else {
                hasSpawnChance = false;
                chance = 1.0;
            }
            Object wlOpt = optionalOption(p, "DIMENSIONWL");
            Object blOpt = optionalOption(p, "DIMENSIONBL");
            whitelist = wlOpt != null && p.getIntList != null ? (List<?>) p.getIntList.invoke(null, wlOpt) : Collections.emptyList();
            blacklist = blOpt != null && p.getIntList != null ? (List<?>) p.getIntList.invoke(null, blOpt) : Collections.emptyList();
        }

        @SuppressWarnings("unchecked")
        private static Object option(RoguelikeDungeonPrediction p, String name) {
            return Enum.valueOf((Class) p.options, name);
        }

        @Nullable
        @SuppressWarnings("unchecked")
        private static Object optionalOption(RoguelikeDungeonPrediction p, String name) {
            try {
                return Enum.valueOf((Class) p.options, name);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

    }

}
