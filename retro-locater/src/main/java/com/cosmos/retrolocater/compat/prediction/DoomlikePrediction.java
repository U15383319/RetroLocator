package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Random;

/**
 * Doomlike Dungeons (1.14). GenerationHandler#isDungeonCenter picks one chunk per cell of a grid (the cell size is
 * "factor" chunks, from the frequency config) with a random seeded from the seed, the dimension and the cell, skips
 * biomes the config excludes and chunks near spawn; Dungeon then picks a theme for the biome at the centre
 * (BiomeSets#getTheme) and builds nothing if no theme suits it. None of it looks at terrain, so the dungeons are
 * predicted exactly. A dungeon is built chunk by chunk as the chunks around its centre generate, up to 6 chunks out.
 */
public final class DoomlikePrediction implements ChunkPredictor {

    public static final String ID = "dldungeonsjbg:GenerationHandler";

    private static final String MOD_ID = "dldungeonsjbg";
    private static final String TESTED_VERSION = "1.14.17";
    private static final String TESTED_LOGIC = "1a321734fa00d65a";
    private static final String[] METHODS = {
            "jaredbgreat.dldungeons.GenerationHandler#isDungeonCenter",
            "jaredbgreat.dldungeons.themes.BiomeSets#getTheme",
            "jaredbgreat.dldungeons.planner.Dungeon#<init>"
    };

    private final Field factor;
    private final Field minXZ;
    private final Field dimensions;
    private final Field biomeExclusions;
    private final Field positiveDims;
    private final Field naturalSpawn;
    private final Field obeyRule;
    private final Method randomFromSeed;
    private final Method getTheme;

    private DoomlikePrediction() throws ReflectiveOperationException {
        Class<?> handler = Class.forName("jaredbgreat.dldungeons.GenerationHandler");
        factor = accessible(handler, "factor");
        minXZ = accessible(handler, "minXZ");
        dimensions = accessible(handler, "dimensions");
        Class<?> config = Class.forName("jaredbgreat.dldungeons.ConfigHandler");
        biomeExclusions = accessible(config, "biomeExclusions");
        positiveDims = accessible(config, "positiveDims");
        naturalSpawn = accessible(config, "naturalSpawn");
        obeyRule = accessible(config, "obeyRule");
        randomFromSeed = Class.forName("jaredbgreat.dldungeons.util.math.SpatialHash").getMethod("randomFromSeed", long.class, int.class, int.class, int.class);
        getTheme = Class.forName("jaredbgreat.dldungeons.themes.BiomeSets").getMethod("getTheme", Biome.class, Random.class, int.class);
    }

    private static Field accessible(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    public static void register() {
        try {
            DoomlikePrediction prediction = new DoomlikePrediction();
            // Matched against the dungeon's recorded pieces, which grow to the whole dungeon as its chunks generate
            Predictions.define(ID).matchDistance(96).settleRadius(1).reliability(Reliability.EXACT).testedWith(MOD_ID, TESTED_VERSION)
                    .logic(TESTED_LOGIC, METHODS).possibleIn(prediction::canGenerateIn).register(prediction);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Doomlike Dungeons", e);
        }
    }

    /**
     * GenerationHandler#generate and the dimension list of isDungeonCenter
     */
    private boolean canGenerateIn(WorldServer world) {
        try {
            return naturalSpawn.getBoolean(null) && (!obeyRule.getBoolean(null) || world.getWorldInfo().isMapFeaturesEnabled())
                    && ((Collection<?>) dimensions.get(null)).contains(world.provider.getDimension()) == positiveDims.getBoolean(null);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        try {
            if (!canGenerateIn(world) || !isDungeonCenter(world, chunkX, chunkZ)) {
                return Prediction.NONE;
            }
            // Dungeon(World, Coords): no theme for the biome at the centre, no dungeon
            int dimension = world.provider.getDimension();
            Random random = (Random) randomFromSeed.invoke(null, world.getSeed(), chunkX, chunkZ, dimension);
            if (getTheme.invoke(null, Predictions.biomeAt(world, chunkX * 16, chunkZ * 16), random, dimension) == null) {
                return Prediction.NONE;
            }
            return Prediction.at(new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8));
        } catch (ReflectiveOperationException e) {
            return Prediction.NONE;
        }
    }

    /**
     * GenerationHandler#isDungeonCenter, the dimension check aside; int arithmetic as written there
     */
    private boolean isDungeonCenter(WorldServer world, int chunkX, int chunkZ) throws ReflectiveOperationException {
        int cell = factor.getInt(null);
        int minimum = minXZ.getInt(null);
        BlockPos spawn = world.getSpawnPoint();
        if (Math.abs(chunkX - spawn.getX() / 16) < minimum || Math.abs(chunkZ - spawn.getZ() / 16) < minimum) {
            return false;
        }
        Random random = new Random(world.getSeed() + world.provider.getDimension() + 2027L * (chunkX / cell) + 1987L * (chunkZ / cell));
        int xRandom = random.nextInt();
        int zRandom = random.nextInt();
        if ((chunkX + xRandom) % cell != 0 || (chunkZ + zRandom) % cell != 0) {
            return false;
        }
        Collection<?> excluded = (Collection<?>) biomeExclusions.get(null);
        for (BiomeDictionary.Type type : BiomeDictionary.getTypes(Predictions.biomeAt(world, chunkX * 16, chunkZ * 16))) {
            if (excluded.contains(type)) {
                return false;
            }
        }
        return true;
    }

}
