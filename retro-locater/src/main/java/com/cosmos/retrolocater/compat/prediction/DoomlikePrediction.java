package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.Reliability;
import cpw.mods.fml.common.Loader;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Random;

/**
 * Doomlike Dungeons (1.7.10, modid "dldungeonsjdg" or "dldungeonsjbg"):
 * Replays jaredbgreat.dldungeons.GenerationHandler's grid center selection and BiomeSets theme check.
 */
public final class DoomlikePrediction implements ChunkPredictor {

    private final String id;
    private final Field factor;
    private final Field minXZ;
    private final Field dimensions;
    private final Field biomeExclusions;
    private final Field positiveDims;
    private final Field naturalSpawn;
    private final Field obeyRule;
    @Nullable
    private final Method getTheme;

    private DoomlikePrediction(String modId) throws ReflectiveOperationException {
        this.id = modId + ":GenerationHandler";
        Class<?> handler = Class.forName("jaredbgreat.dldungeons.GenerationHandler");
        factor = accessible(handler, "factor");
        minXZ = accessible(handler, "minXZ");
        dimensions = accessible(handler, "dimensions");
        Class<?> config = Class.forName("jaredbgreat.dldungeons.ConfigHandler");
        biomeExclusions = accessible(config, "biomeExclusions");
        positiveDims = accessible(config, "positiveDims");
        naturalSpawn = accessible(config, "naturalSpawn");
        obeyRule = accessible(config, "obeyRule");
        getTheme = findGetTheme();
    }

    @Nullable
    private static Method findGetTheme() {
        try {
            Class<?> sets = Class.forName("jaredbgreat.dldungeons.themes.BiomeSets");
            try {
                return sets.getMethod("getTheme", BiomeGenBase.class, Random.class, int.class);
            } catch (NoSuchMethodException e) {
                return sets.getMethod("getTheme", BiomeGenBase.class, Random.class);
            }
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static Field accessible(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    public static void register() {
        String modId = Loader.isModLoaded("dldungeonsjdg") ? "dldungeonsjdg" : "dldungeonsjbg";
        try {
            DoomlikePrediction prediction = new DoomlikePrediction(modId);
            Predictions.define(prediction.id)
                    .matchDistance(96)
                    .settleRadius(1)
                    .reliability(Reliability.EXACT)
                    .testedWith(modId, "1.11.0.1")
                    .logic("152d2cd73516654d", "jaredbgreat.dldungeons.GenerationHandler#generate")
                    .possibleIn(prediction::canGenerateIn)
                    .register(prediction);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Doomlike Dungeons", e);
        }
    }

    private boolean canGenerateIn(WorldServer world) {
        try {
            return naturalSpawn.getBoolean(null)
                    && (!obeyRule.getBoolean(null) || world.getWorldInfo().isMapFeaturesEnabled())
                    && ((Collection<?>) dimensions.get(null)).contains(world.provider.dimensionId) == positiveDims.getBoolean(null);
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
            if (getTheme != null) {
                BiomeGenBase biome = Predictions.biomeAt(world, chunkX * 16, chunkZ * 16);
                Object theme = getTheme.getParameterCount() == 3
                        ? getTheme.invoke(null, biome, new ReplayRandom(0), world.provider.dimensionId)
                        : getTheme.invoke(null, biome, new ReplayRandom(0));
                if (theme == null) {
                    return Prediction.NONE;
                }
            }
            return Prediction.at(new BlockPos(chunkX * 16 + 8, 40, chunkZ * 16 + 8));
        } catch (ReflectiveOperationException e) {
            return Prediction.NONE;
        }
    }

    private boolean isDungeonCenter(WorldServer world, int chunkX, int chunkZ) throws ReflectiveOperationException {
        int cell = factor.getInt(null);
        if (cell <= 0) {
            return false;
        }
        int minimum = minXZ.getInt(null);
        ChunkCoordinates spawn = world.getSpawnPoint();
        if (Math.abs(chunkX - spawn.posX / 16) < minimum || Math.abs(chunkZ - spawn.posZ / 16) < minimum) {
            return false;
        }
        Random random = new ReplayRandom(world.getSeed() + world.provider.dimensionId + 2027L * (chunkX / cell) + 1987L * (chunkZ / cell));
        int xRandom = random.nextInt();
        int zRandom = random.nextInt();
        if ((chunkX + xRandom) % cell != 0 || (chunkZ + zRandom) % cell != 0) {
            return false;
        }
        Collection<?> excluded = (Collection<?>) biomeExclusions.get(null);
        BiomeGenBase biome = Predictions.biomeAt(world, chunkX * 16, chunkZ * 16);
        for (BiomeDictionary.Type type : BiomeDictionary.getTypesForBiome(biome)) {
            if (excluded.contains(type)) {
                return false;
            }
        }
        return true;
    }

}
