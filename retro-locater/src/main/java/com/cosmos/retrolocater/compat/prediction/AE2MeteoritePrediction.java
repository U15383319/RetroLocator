package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.compat.AE2MeteoriteCompat;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Random;

/**
 * Applied Energistics 2 (GTNH / Unofficial 1.7.10 grid-based MeteoriteWorldGen):
 * Replays appeng.worldgen.MeteoriteWorldGen's deterministic grid seeding (Platform.seedFromGrid).
 * Legacy rv2/rv3 builds that lack Platform.seedFromGrid skip registration gracefully.
 */
public final class AE2MeteoritePrediction implements ChunkPredictor {

    public static final String ID = "appliedenergistics2:MeteoriteWorldGen";

    private final Object worldGenRegistry;
    private final Method isWorldGenEnabled;
    private final Object meteoritesEnum;
    private final Object aeConfig;
    private final Field minMeteoriteDistance;
    private final Field meteoriteSpawnChance;

    @SuppressWarnings("unchecked")
    private AE2MeteoritePrediction() throws ReflectiveOperationException {
        // Verify grid-based AE2 Unofficial (GTNH) is present
        Class.forName("appeng.util.Platform").getMethod("seedFromGrid", Random.class, long.class, long.class, long.class);
        Class<?> registryClass = Class.forName("appeng.core.features.registries.WorldGenRegistry");
        worldGenRegistry = registryClass.getField("INSTANCE").get(null);
        Class<? extends Enum> worldGenType = (Class<? extends Enum>) Class.forName("appeng.api.features.IWorldGen$WorldGenType");
        meteoritesEnum = Enum.valueOf((Class) worldGenType, "Meteorites");
        isWorldGenEnabled = registryClass.getMethod("isWorldGenEnabled", worldGenType, World.class);

        Class<?> configClass = Class.forName("appeng.core.AEConfig");
        aeConfig = configClass.getField("instance").get(null);
        minMeteoriteDistance = configClass.getField("minMeteoriteDistance");
        meteoriteSpawnChance = configClass.getField("meteoriteSpawnChance");
    }

    public static void register() {
        try {
            AE2MeteoritePrediction predictor = new AE2MeteoritePrediction();
            Predictions.define(ID)
                    .matchDistance(48)
                    .reliability(Reliability.MEDIUM)
                    .testedWith("appliedenergistics2", "rv3-beta-1104-GTNH")
                    .logic("e5505e288f1595bd", "appeng.worldgen.MeteoriteWorldGen#generate", "appeng.util.Platform#seedFromGrid")
                    .confirmedBy((world, pos) -> AE2MeteoriteCompat.hasMeteoriteNear(world, pos.getX(), pos.getZ(), 48))
                    .possibleIn(predictor::canGenerateIn)
                    .register(predictor);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            // Standard rv2/rv3 AE2 uses a non-grid dynamic placer; generic WorldGenCapture handles it
        }
    }

    private boolean canGenerateIn(WorldServer world) {
        try {
            return (Boolean) isWorldGenEnabled.invoke(worldGenRegistry, meteoritesEnum, world);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        if (!canGenerateIn(world)) {
            return Prediction.NONE;
        }
        try {
            int dim = world.provider.dimensionId;
            int gridCellSize = readDimInt((String[]) minMeteoriteDistance.get(aeConfig), dim);
            if (gridCellSize <= 0) {
                return Prediction.NONE;
            }
            int margin = Math.max(1, gridCellSize / 10);
            int gridX = Math.floorDiv(chunkX << 4, gridCellSize);
            int gridZ = Math.floorDiv(chunkZ << 4, gridCellSize);

            ReplayRandom rng = new ReplayRandom(world.getSeed());
            long xSeed = rng.nextLong() >> 3;
            long zSeed = rng.nextLong() >> 3;
            rng.setSeed((xSeed * gridX + zSeed * gridZ) ^ world.getSeed());

            // Mirror AE2's exact loop over meteoriteSpawnChance (consumes rng.nextDouble() on matching dim and dim 0).
            // In GTNH MeteoriteWorldGen#generate, check == 1 chooses sky-drop depth (180..199) and check == 0 chooses
            // buried depth (128); both still schedule MeteoriteSpawn unless no config entry matched (-3124).
            String[] chances = (String[]) meteoriteSpawnChance.get(aeConfig);
            int check = -3124;
            for (String chance : chances) {
                String[] split = chance.split("=");
                if (split.length < 2) {
                    continue;
                }
                if (split[0].equals(String.valueOf(dim))) {
                    check = rng.nextDouble() < Double.parseDouble(split[1]) ? 1 : 0;
                }
                if (split[0].equals("0") && check == -3124) {
                    check = rng.nextDouble() < Double.parseDouble(split[1]) ? 1 : 0;
                }
            }
            if (check == -3124) {
                return Prediction.NONE;
            }
            int span = gridCellSize - 2 * margin;
            if (span <= 0) {
                return Prediction.NONE;
            }
            int meteorX = gridX * gridCellSize + rng.nextInt(span) + margin;
            int meteorZ = gridZ * gridCellSize + rng.nextInt(span) + margin;
            int y = check == 1 ? 180 + rng.nextInt(20) : 128;
            if ((meteorX >> 4) == chunkX && (meteorZ >> 4) == chunkZ) {
                return Prediction.at(new BlockPos(meteorX, y, meteorZ));
            }
        } catch (ReflectiveOperationException | NumberFormatException ignored) {
        }
        return Prediction.NONE;
    }

    private static int readDimInt(String[] entries, int dim) {
        int fallback = -1;
        for (String entry : entries) {
            String[] split = entry.split("=");
            if (split.length < 2) {
                continue;
            }
            if (split[0].equals(String.valueOf(dim))) {
                return Math.max(8, Integer.parseInt(split[1]));
            }
            if (split[0].equals("0") && fallback < 0) {
                fallback = Integer.parseInt(split[1]);
            }
        }
        return fallback;
    }

}
