package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Method;

/**
 * Raids Backport's pillager outposts. One chunk per region of `maxDistance` chunks (its config) from the seed, kept
 * if the biomes there are in its list and vanilla's nearest village not yet generated is far enough away. The mod's
 * own canSpawnStructureAtCoords decides it without touching the world's blocks, so it is asked directly. In
 * unexplored land it answers as generating would; near explored land it can only miss outposts, not invent them: a
 * village that has generated no longer counts, so an outpost may still come where the answer was no.
 */
public final class PillagerOutpostPrediction implements ChunkPredictor {

    private static final String MOD_ID = "raids";
    public static final String ID = MOD_ID + ":WorldGenOutpost";
    private static final String TESTED_VERSION = "1.1.5a";
    private static final String TESTED_LOGIC = "48781af33064aa49";
    private static final String OUTPOST = "net.smileycorp.raids.common.world.WorldGenOutpost";

    private final Object generator;
    private final Method canSpawn;
    private final Method canGenerateInDimension;

    private PillagerOutpostPrediction() throws ReflectiveOperationException {
        Class<?> type = Class.forName(OUTPOST);
        generator = type.getField("INSTANCE").get(null);
        canSpawn = type.getDeclaredMethod("canSpawnStructureAtCoords", World.class, int.class, int.class);
        canSpawn.setAccessible(true);
        canGenerateInDimension = Class.forName("net.smileycorp.raids.config.OutpostConfig").getMethod("canGenerateInDimension", int.class);
    }

    public static void register() {
        try {
            PillagerOutpostPrediction prediction = new PillagerOutpostPrediction();
            Predictions.define(ID).matchDistance(40).settleRadius(1).reliability(Reliability.HIGH).dependsOnExploration()
                    .testedWith(MOD_ID, TESTED_VERSION)
                    .logic(TESTED_LOGIC, OUTPOST + "#generate", OUTPOST + "#canSpawnStructureAtCoords")
                    .possibleIn(prediction::canGenerateIn).register(prediction);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Raids Backport", e);
        }
    }

    private boolean canGenerateIn(WorldServer world) {
        try {
            return (Boolean) canGenerateInDimension.invoke(null, world.provider.getDimension());
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        try {
            if (!(Boolean) canSpawn.invoke(generator, world, chunkX, chunkZ)) {
                return Prediction.NONE;
            }
            return Prediction.at(new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8));
        } catch (ReflectiveOperationException e) {
            return Prediction.NONE;
        }
    }

}
