package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * Roguelike Dungeons -- Fnar's Edition, the fork RLCraft and other big packs ship. Dungeon#generateInChunkIfPossible
 * (2.4.6): every chunk whose coordinates are both multiples of three times the spawn frequency is a candidate, a
 * random seeded from its coordinates rolls the spawn chance, then up to spawnAttempts spots within half that spacing
 * of the chunk's corner are tried. The spots come from a random seeded with the world seed alone, so every candidate
 * chunk tries the same offsets. A spot is taken when the ground there is flat and solid and no vanilla structure is
 * within the configured distance; neither is replayed, except that spots in oceans and rivers are passed over (their
 * ground is under water, which Fnar's check rejects). The prediction is the first remaining spot.
 * <p>
 * Up to 2.4.4 (Dungeon#spawnInChunk, still in RLCraft 2.9.3, RAD and MC Eternal) the candidate chunks are the same,
 * but the spots come from the random Forge hands the generator for that chunk, and the water check does nothing
 * (WorldEditor1_12#isMaterialAt always says no), so spots in oceans and rivers count too. The kind of dungeon is then
 * chosen by the spot's biome, and where none fits (none of the built-in ones does in oceans, rivers or on beaches)
 * nothing is built and no other spot is tried; this is asked of the mod's own settings (the pack's included) at the
 * first spot. 2.4.6 has the same rule, but with water spots passed over it rarely matters there (tested: no
 * measurable gain), so it isn't asked.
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
    private static final String TESTED_VERSION = "2.4.6";

    /**
     * The same for the older placement (Dungeon#spawnInChunk), tested with 2.4.4
     */
    private static final String LEGACY_LOGIC = "5bfe819a2b512f17";
    private static final String[] LEGACY_METHODS = {
            "com.github.fnar.roguelike.worldgen.DungeonGenerator1_12#generate",
            "greymerk.roguelike.dungeon.Dungeon#spawnInChunk",
            "greymerk.roguelike.dungeon.Dungeon#canSpawnInChunk",
            "greymerk.roguelike.dungeon.Dungeon#getDimension",
            "greymerk.roguelike.dungeon.Dungeon#isSpawnFrequencyHit",
            "greymerk.roguelike.dungeon.Dungeon#getSpawnFrequency",
            "greymerk.roguelike.dungeon.Dungeon#isSpawnChanceHit",
            "greymerk.roguelike.dungeon.Dungeon#selectLocation",
            "greymerk.roguelike.dungeon.Dungeon#getNearbyCoord",
            "greymerk.roguelike.dungeon.Dungeon#getSpawnRadius",
            "greymerk.roguelike.dungeon.Dungeon#getDungeonSettingsMaybe",
            "com.github.fnar.minecraft.WorldEditor1_12#isMaterialAt"
    };
    private static final String LEGACY_VERSION = "2.4.4";

    /**
     * Whether the loaded version places dungeons the older way (Dungeon#spawnInChunk)
     */
    private final boolean legacy;
    /**
     * Up to 2.4.4: Dungeon.settingsResolver, its chooseDungeonSetting(WorldEditor, Coord), and what to build those
     * from; null otherwise
     */
    private final Field resolver;
    private final Method chooseSetting;
    private final Constructor<?> newEditor;
    private final Constructor<?> newCoord;
    private final Object randomDungeons;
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
        Class<?> dungeon = Class.forName("greymerk.roguelike.dungeon.Dungeon");
        legacy = hasMethod(dungeon, "spawnInChunk");
        if (legacy) {
            Class<?> coord = Class.forName("greymerk.roguelike.worldgen.Coord");
            resolver = dungeon.getField("settingsResolver");
            chooseSetting = resolver.getType().getMethod("chooseDungeonSetting", Class.forName("greymerk.roguelike.worldgen.WorldEditor"), coord);
            newEditor = Class.forName("com.github.fnar.minecraft.WorldEditor1_12").getConstructor(World.class);
            newCoord = coord.getConstructor(int.class, int.class, int.class);
            randomDungeons = config.getField("RANDOM").get(null);
        } else {
            resolver = null;
            chooseSetting = null;
            newEditor = null;
            newCoord = null;
            randomDungeons = null;
        }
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
            Predictions.define(ID).matchDistance(radius + DUNGEON_SIZE).reach(radius).reliability(Reliability.HIGH)
                    .testedWith("roguelike", dungeons.legacy ? LEGACY_VERSION : TESTED_VERSION)
                    .logic(dungeons.legacy ? LEGACY_LOGIC : TESTED_LOGIC, dungeons.legacy ? LEGACY_METHODS : TESTED_METHODS)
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
        // Dungeon#selectLocation, with WorldEditor1_12's random, or up to 2.4.4 the one Forge hands the generator
        int x = chunkX * 16;
        int z = chunkZ * 16;
        int radius = s.radius();
        Random random = legacy ? ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ) : new Random(Objects.hash(world.getSeed()));
        for (int i = 0; i < s.attempts; i++) {
            int distance = random.nextInt(radius);
            double angle = random.nextDouble() * 2.0 * Math.PI;
            int spotX = x + (int) (Math.cos(angle) * distance);
            int spotZ = z + (int) (Math.sin(angle) * distance);
            if (legacy) {
                // Up to 2.4.4 the first spot whose ground passes is taken, under water too, and if no kind of
                // dungeon can be built there (none of the built-in ones in oceans, rivers or on beaches) nothing
                // is built and no other spot is tried
                return hasDungeonKind(world, s, spotX, spotZ) ? Prediction.near(new BlockPos(spotX, 0, spotZ), new BlockPos(x, 0, z)) : Prediction.NONE;
            }
            if (!isUnderWater(Predictions.biomeAt(world, spotX, spotZ))) {
                return Prediction.near(new BlockPos(spotX, 0, spotZ), new BlockPos(x, 0, z));
            }
        }
        return Prediction.NONE;
    }

    /**
     * Dungeon#getDungeonSettingsMaybe up to 2.4.4: whether a kind of dungeon (built-in or from the pack's own
     * settings) can be built at this spot, asked of the mod's own settings
     */
    private boolean hasDungeonKind(WorldServer world, Settings s, int x, int z) {
        if (s.randomDungeons) {
            return true;
        }
        try {
            Object settingsResolver = resolver.get(null);
            return settingsResolver != null
                    && ((Optional<?>) chooseSetting.invoke(settingsResolver, newEditor.newInstance(world), newCoord.newInstance(x, 0, z))).isPresent();
        } catch (ReflectiveOperationException | RuntimeException e) {
            // Can't tell: keep the prediction
            return true;
        }
    }

    private static boolean hasMethod(Class<?> type, String name) {
        for (Method method : type.getDeclaredMethods()) {
            if (method.getName().equals(name)) {
                return true;
            }
        }
        return false;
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
        /**
         * RogueConfig.RANDOM: every dungeon gets random settings, so any spot will do
         */
        final boolean randomDungeons;

        Settings(RoguelikeFnarPrediction p) throws ReflectiveOperationException {
            enabled = (Boolean) p.getBoolean.invoke(p.enabled);
            frequency = (Integer) p.getInt.invoke(p.frequency);
            chance = (Double) p.getDouble.invoke(p.chance);
            attempts = (Integer) p.getInt.invoke(p.attempts);
            randomDungeons = p.randomDungeons != null && (Boolean) p.getBoolean.invoke(p.randomDungeons);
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
