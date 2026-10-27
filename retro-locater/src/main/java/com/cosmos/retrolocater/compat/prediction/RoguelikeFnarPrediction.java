package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import java.lang.reflect.Method;
import java.util.Objects;
import java.util.Random;

/**
 * Roguelike Dungeons -- Fnar's Edition (2.4.6), the fork RLCraft ships. Dungeon#generateInChunkIfPossible: every
 * chunk whose coordinates are both multiples of three times the spawn frequency is a candidate, a random seeded
 * from its coordinates rolls the spawn chance, then up to spawnAttempts spots within half that spacing of the
 * chunk's corner are tried. The spots come from a random seeded with the world seed alone, so every candidate
 * chunk tries the same offsets. A spot is taken when the ground there is flat and solid and no vanilla structure
 * is within the configured distance; neither is replayed, except that spots in oceans and rivers are passed over
 * (their ground is under water, which Fnar's check rejects). The prediction is the first remaining spot.
 */
public final class RoguelikeFnarPrediction implements ChunkPredictor {

    public static final String ID = "roguelike:DungeonGenerator1_12";

    private static final String GENERATOR = "com.github.fnar.roguelike.worldgen.DungeonGenerator1_12";
    private static final String CONFIG = "greymerk.roguelike.config.RogueConfig";
    /**
     * A dungeon's recorded center can be this far from its entrance
     */
    private static final int DUNGEON_SIZE = 40;

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String TESTED_LOGIC = "5d21af85f68b8ccb";
    private static final String[] TESTED_METHODS = {
            "com.github.fnar.roguelike.worldgen.DungeonGenerator1_12#generate",
            "com.github.fnar.minecraft.WorldEditor1_12#<init>",
            "greymerk.roguelike.dungeon.Dungeon#generateInChunkIfPossible",
            "greymerk.roguelike.dungeon.Dungeon#isDungeonChunk",
            "greymerk.roguelike.dungeon.Dungeon#isSpawnFrequencyHit",
            "greymerk.roguelike.dungeon.Dungeon#getSpawnFrequency",
            "greymerk.roguelike.dungeon.Dungeon#isSpawnChanceHit",
            "greymerk.roguelike.dungeon.Dungeon#selectLocation",
            "greymerk.roguelike.dungeon.Dungeon#getNearbyCoord",
            "greymerk.roguelike.dungeon.Dungeon#getSpawnRadius"
    };

    private final Object enabled;
    private final Object frequency;
    private final Object chance;
    private final Object attempts;
    private final Method getBoolean;
    private final Method getInt;
    private final Method getDouble;
    private final Method isValidDimension;
    private volatile Settings settings;
    private volatile long settingsTime;

    private RoguelikeFnarPrediction() throws ReflectiveOperationException {
        Class<?> config = Class.forName(CONFIG);
        enabled = config.getField("DUNGEONS_SPAWN_ENABLED").get(null);
        frequency = config.getField("DUNGEONS_SPAWN_FREQUENCY").get(null);
        chance = config.getField("DUNGEONS_SPAWN_CHANCE").get(null);
        attempts = config.getField("DUNGEONS_SPAWN_ATTEMPTS").get(null);
        getBoolean = config.getMethod("getBoolean");
        getInt = config.getMethod("getInt");
        getDouble = config.getMethod("getDouble");
        isValidDimension = Class.forName("greymerk.roguelike.dungeon.settings.SpawnCriteria").getMethod("isValidDimension", int.class);
        settings = new Settings(this);
        settingsTime = System.currentTimeMillis();
    }

    /**
     * Whether the loaded Roguelike Dungeons is Fnar's Edition
     */
    public static boolean isPresent() {
        try {
            Class.forName(GENERATOR, false, RoguelikeFnarPrediction.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public static void register() {
        try {
            RoguelikeFnarPrediction dungeons = new RoguelikeFnarPrediction();
            int radius = dungeons.settings.radius();
            Predictions.define(ID).matchDistance(radius + DUNGEON_SIZE).reach(radius).reliability(Reliability.HIGH).testedWith("roguelike", "2.4.6").logic(TESTED_LOGIC, TESTED_METHODS)
                    .possibleIn(dungeons::canGenerateIn).register(dungeons);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Roguelike Dungeons", e);
        }
    }

    private boolean canGenerateIn(WorldServer world) {
        Settings s = settings();
        return s.enabled && s.isValidDimension(this, world.provider.getDimension());
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        Settings s = settings();
        int spacing = s.spacing();
        // Dungeon#isDungeonChunk
        if (chunkX % spacing != 0 || chunkZ % spacing != 0 || !canGenerateIn(world)
                || !(new Random(Objects.hash(chunkX, chunkZ, 31)).nextFloat() < s.chance)) {
            return Prediction.NONE;
        }
        // Dungeon#selectLocation, with WorldEditor1_12's random
        int x = chunkX * 16;
        int z = chunkZ * 16;
        int radius = s.radius();
        Random random = new Random(Objects.hash(world.getSeed()));
        for (int i = 0; i < s.attempts; i++) {
            int distance = random.nextInt(radius);
            double angle = random.nextDouble() * 2.0 * Math.PI;
            int spotX = x + (int) (Math.cos(angle) * distance);
            int spotZ = z + (int) (Math.sin(angle) * distance);
            if (!isUnderWater(Predictions.biomeAt(world, spotX, spotZ))) {
                return Prediction.near(new BlockPos(spotX, 0, spotZ), new BlockPos(x, 0, z));
            }
        }
        return Prediction.NONE;
    }

    private static boolean isUnderWater(Biome biome) {
        return BiomeDictionary.hasType(biome, Type.OCEAN) || BiomeDictionary.hasType(biome, Type.RIVER);
    }

    private Settings settings() {
        if (System.currentTimeMillis() - settingsTime > 1000) {
            try {
                settings = new Settings(this);
            } catch (ReflectiveOperationException | RuntimeException e) {
                // Keep the last settings that could be read
            }
            settingsTime = System.currentTimeMillis();
        }
        return settings;
    }

    private static final class Settings {

        final boolean enabled;
        final int frequency;
        final double chance;
        final int attempts;

        Settings(RoguelikeFnarPrediction p) throws ReflectiveOperationException {
            enabled = (Boolean) p.getBoolean.invoke(p.enabled);
            frequency = (Integer) p.getInt.invoke(p.frequency);
            chance = (Double) p.getDouble.invoke(p.chance);
            attempts = (Integer) p.getInt.invoke(p.attempts);
        }

        /**
         * Dungeon#getSpawnFrequency, in chunks
         */
        int spacing() {
            return 3 * Math.max(2, frequency);
        }

        /**
         * Dungeon#getSpawnRadius, in blocks
         */
        int radius() {
            return spacing() * 16 / 2;
        }

        boolean isValidDimension(RoguelikeFnarPrediction p, int dimension) {
            try {
                return (Boolean) p.isValidDimension.invoke(null, dimension);
            } catch (ReflectiveOperationException e) {
                return false;
            }
        }

    }

}
