package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Roguelike Dungeons (1.8.0). Dungeon#spawnInChunk: a grid like vanilla villages picks candidate chunks, a random
 * seeded from the chunk coordinates rolls the spawn chance, then up to 50 spots 40 to 100 blocks from the chunk are
 * tried on Forge's chunk random. A spot is taken when its biome isn't a river, beach, mushroom island or ocean, no
 * stronghold is within 300 blocks, and the ground there is flat and solid. Everything but the ground is replayed,
 * so the prediction is the first spot whose biome and strongholds allow it; when the ground rules that one out the
 * dungeon is at a later spot, still within 100 blocks of the chunk.
 */
public final class RoguelikeDungeonPrediction implements ChunkPredictor {

    public static final String ID = "roguelike:DungeonGenerator";

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String TESTED_LOGIC = "b56faf2e5f14df59";
    private static final String[] TESTED_METHODS = {
            "greymerk.roguelike.DungeonGenerator#generate",
            "greymerk.roguelike.dungeon.Dungeon#spawnInChunk",
            "greymerk.roguelike.dungeon.Dungeon#canSpawnInChunk",
            "greymerk.roguelike.dungeon.Dungeon#isVillageChunk",
            "greymerk.roguelike.dungeon.Dungeon#generateNear",
            "greymerk.roguelike.dungeon.Dungeon#getNearbyCoord",
            "greymerk.roguelike.dungeon.Dungeon#validLocation"
    };

    private static final int ATTEMPTS = 50;
    private static final int MIN_DISTANCE = 40;
    private static final int MAX_DISTANCE = 100;
    /**
     * A dungeon's recorded center can be this far from its entrance
     */
    private static final int DUNGEON_SIZE = 40;
    private static final Type[] INVALID_BIOMES = {Type.RIVER, Type.BEACH, Type.MUSHROOM, Type.OCEAN};

    private final Method getBoolean;
    private final Method getInt;
    private final Method getDouble;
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
        getDouble = config.getMethod("getDouble", config);
        getIntList = config.getMethod("getIntList", config);
        settings = new Settings(this);
        settingsTime = System.currentTimeMillis();
    }

    public static void register() {
        try {
            RoguelikeDungeonPrediction dungeons = new RoguelikeDungeonPrediction();
            Predictions.define(ID).matchDistance(MAX_DISTANCE + DUNGEON_SIZE).reach(MAX_DISTANCE).reliability(Reliability.MEDIUM)
                    .testedWith("roguelike", "1.8.0").logic(TESTED_LOGIC, TESTED_METHODS).possibleIn(dungeons::canGenerateIn).register(dungeons);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Roguelike Dungeons", e);
        }
    }

    /**
     * The config and dimension lists of Dungeon#canSpawnInChunk, and a biome dungeons can be in
     */
    private boolean canGenerateIn(WorldServer world) {
        Settings s = settings();
        int dimension = world.provider.getDimension();
        return s.naturalSpawn && !s.blacklist.contains(dimension) && (s.whitelist.isEmpty() || s.whitelist.contains(dimension))
                && Predictions.mayHaveBiome(world, RoguelikeDungeonPrediction::isValidBiome);
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        Settings s = settings();
        // Dungeon#canSpawnInChunk
        if (!canGenerateIn(world) || !isVillageChunk(world, chunkX, chunkZ, s.frequency)
                || !(new Random(Objects.hash(chunkX, chunkZ, 31)).nextFloat() < s.chance)) {
            return Prediction.NONE;
        }
        // Dungeon#generateNear around the chunk
        int x = chunkX * 16 + 4;
        int z = chunkZ * 16 + 4;
        Random random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
        for (int i = 0; i < ATTEMPTS; i++) {
            int distance = MIN_DISTANCE + random.nextInt(MAX_DISTANCE - MIN_DISTANCE);
            double angle = random.nextDouble() * 2.0 * Math.PI;
            BlockPos spot = new BlockPos(x + (int) (Math.cos(angle) * distance), 0, z + (int) (Math.sin(angle) * distance));
            if (isValidSpot(world, spot)) {
                return Prediction.near(spot, new BlockPos(x, 0, z));
            }
        }
        return Prediction.NONE;
    }

    private static boolean isValidBiome(Biome biome) {
        for (Type type : INVALID_BIOMES) {
            if (BiomeDictionary.hasType(biome, type)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The parts of Dungeon#validLocation that don't need the terrain
     */
    private static boolean isValidSpot(WorldServer world, BlockPos spot) {
        if (!isValidBiome(Predictions.biomeAt(world, spot.getX(), spot.getZ()))) {
            return false;
        }
        BlockPos stronghold;
        try {
            stronghold = world.getChunkProvider().getNearestStructurePos(world, "Stronghold", spot, false);
        } catch (NullPointerException e) {
            stronghold = null;
        }
        if (stronghold == null) {
            return true;
        }
        // Coord#distance, which includes the height
        double dx = stronghold.getX() - spot.getX();
        double dy = stronghold.getY() - spot.getY();
        double dz = stronghold.getZ() - spot.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz) >= 300.0;
    }

    /**
     * Dungeon#isVillageChunk
     */
    private static boolean isVillageChunk(WorldServer world, int chunkX, int chunkZ, int frequency) {
        int min = Math.max(2, 8 * frequency / 10);
        int max = Math.max(8, 32 * frequency / 10);
        if (max - min <= 0) {
            return false;
        }
        int cellX = (chunkX < 0 ? chunkX - (max - 1) : chunkX) / max;
        int cellZ = (chunkZ < 0 ? chunkZ - (max - 1) : chunkZ) / max;
        // World#setRandomSeed, without touching the world's own random
        Random random = new Random(cellX * 341873128712L + cellZ * 132897987541L + world.getSeed() + 10387312);
        return chunkX == cellX * max + random.nextInt(max - min) && chunkZ == cellZ * max + random.nextInt(max - min);
    }

    private Settings settings() {
        if (System.currentTimeMillis() - settingsTime > 1000) {
            try {
                settings = new Settings(this);
            } catch (ReflectiveOperationException e) {
                // Keep the last settings that could be read
            }
            settingsTime = System.currentTimeMillis();
        }
        return settings;
    }

    private static final class Settings {

        final boolean naturalSpawn;
        final int frequency;
        final double chance;
        final List<?> whitelist;
        final List<?> blacklist;

        Settings(RoguelikeDungeonPrediction p) throws ReflectiveOperationException {
            naturalSpawn = (Boolean) p.getBoolean.invoke(null, option(p, "DONATURALSPAWN"));
            frequency = (Integer) p.getInt.invoke(null, option(p, "SPAWNFREQUENCY"));
            chance = (Double) p.getDouble.invoke(null, option(p, "SPAWNCHANCE"));
            whitelist = (List<?>) p.getIntList.invoke(null, option(p, "DIMENSIONWL"));
            blacklist = (List<?>) p.getIntList.invoke(null, option(p, "DIMENSIONBL"));
        }

        @SuppressWarnings("unchecked")
        private static Object option(RoguelikeDungeonPrediction p, String name) {
            return Enum.valueOf((Class) p.options, name);
        }

    }

}
