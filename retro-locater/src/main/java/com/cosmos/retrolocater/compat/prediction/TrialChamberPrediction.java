package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Deeper Depths' trial chambers. Like vanilla's ocean monuments, they sit on a grid of regions from the seed: one
 * chunk per region of `spacing` chunks (its config), picked by the world's random seeded with the region and a salt,
 * kept unless that chunk is in an ocean biome. The mod's own canSpawnStructureAtPos decides it, without touching the
 * world's blocks, so it is asked directly. The chamber is built whole when that chunk populates.
 */
public final class TrialChamberPrediction implements ChunkPredictor {

    private static final String MOD_ID = "deeperdepths";
    public static final String ID = MOD_ID + ":WorldGenTrialChambers";
    private static final String TESTED_VERSION = "1.1.2a";
    private static final String TESTED_LOGIC = "ba007055c3cfc06c";
    private static final String WORLD_GEN = "com.deeperdepths.common.world.DDWorldGen";
    private static final String CHAMBERS = "com.deeperdepths.common.world.chambers.WorldGenTrialChambers";

    private final Object chambers;
    private final Method canSpawn;
    private final Method allowedDimension;
    private final Object entry;
    private final Method spawnChances;

    private TrialChamberPrediction() throws ReflectiveOperationException {
        Class<?> worldGen = Class.forName(WORLD_GEN);
        chambers = worldGen.getField("chambers").get(null);
        canSpawn = Class.forName(CHAMBERS).getDeclaredMethod("canSpawnStructureAtPos", net.minecraft.world.World.class, int.class, int.class);
        canSpawn.setAccessible(true);
        allowedDimension = worldGen.getMethod("isAllowedDimensionTooSpawnIn", int.class);
        Field field = Class.forName("com.deeperdepths.config.WorldConfig").getField("trial_chambers");
        entry = field.get(null);
        spawnChances = entry.getClass().getMethod("getSpawnChances");
    }

    public static void register() {
        try {
            TrialChamberPrediction prediction = new TrialChamberPrediction();
            // A chamber spreads up to 150 blocks around its chunk, all placed as that chunk populates
            Predictions.define(ID).matchDistance(160).settleRadius(1).reliability(Reliability.EXACT)
                    .testedWith(MOD_ID, TESTED_VERSION)
                    .logic(TESTED_LOGIC, WORLD_GEN + "#generate", WORLD_GEN + "#isAllowedDimensionTooSpawnIn", CHAMBERS + "#func_180709_b",
                            CHAMBERS + "#canSpawnStructureAtPos", CHAMBERS + "#isAbleToSpawnHere")
                    .possibleIn(prediction::canGenerateIn).register(prediction);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Deeper Depths", e);
        }
    }

    /**
     * The dimensions in its config, and not turned off (a spacing of 0)
     */
    private boolean canGenerateIn(WorldServer world) {
        try {
            return (Integer) spawnChances.invoke(entry) != 0 && (Boolean) allowedDimension.invoke(null, world.provider.getDimension());
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        try {
            if (!(Boolean) canSpawn.invoke(chambers, world, chunkX, chunkZ)) {
                return Prediction.NONE;
            }
            return Prediction.at(new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8));
        } catch (ReflectiveOperationException e) {
            return Prediction.NONE;
        }
    }

}
