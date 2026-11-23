package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.lang.reflect.Field;
import java.util.Set;

/**
 * Oceanic Expanse's shipwrecks. Its IWorldGenerator looks at the middle of each chunk: in one of its biomes (every
 * ocean by default) it rolls Forge's random for the chunk once per attempt, and builds a shipwreck centred there on
 * each success. Replayed as written, but for its first check, that the top block there isn't air or lava: reading it
 * would generate the chunk, and in an ocean it is water, sand or rock anyway.
 */
public final class ShipwreckPrediction implements ChunkPredictor {

    private static final String MOD_ID = "oe";
    public static final String ID = MOD_ID + ":GeneratorShipwreck";
    private static final String TESTED_VERSION = "1.2.3";
    private static final String TESTED_LOGIC = "7ff31d3cf99b09c2";
    private static final String GENERATOR = "com.sirsquidly.oe.world.structure.GeneratorShipwreck";

    private final Set<Biome> biomes;
    private final int attempts;
    private final int chance;

    private ShipwreckPrediction(Object generator) throws ReflectiveOperationException {
        Class<?> type = generator.getClass();
        biomes = new java.util.HashSet<>(java.util.Arrays.asList((Biome[]) field(type, "biomes").get(generator)));
        attempts = field(type, "attemptsPerChunk").getInt(generator);
        chance = field(type, "chancePerAttempt").getInt(generator);
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    /**
     * The shipwreck generator Oceanic Expanse registered, null if shipwrecks are turned off in its config
     */
    private static Object registered() throws ReflectiveOperationException {
        Field field = GameRegistry.class.getDeclaredField("worldGenerators");
        field.setAccessible(true);
        Class<?> type = Class.forName(GENERATOR);
        for (Object generator : (Set<?>) field.get(null)) {
            if (type.isInstance(generator)) {
                return generator;
            }
        }
        return null;
    }

    public static void register() {
        try {
            Object generator = registered();
            if (generator == null) {
                return;
            }
            ShipwreckPrediction prediction = new ShipwreckPrediction(generator);
            if (prediction.chance <= 0 || prediction.attempts <= 0) {
                return;
            }
            // Centred on the chunk's middle; the largest wreck is about 30 blocks long
            Predictions.define(ID).matchDistance(32).settleRadius(1).reliability(Reliability.HIGH)
                    .testedWith(MOD_ID, TESTED_VERSION)
                    .logic(TESTED_LOGIC, GENERATOR + "#generate")
                    .register(prediction);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Oceanic Expanse", e);
        }
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        BlockPos middle = new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8);
        // The biome map, not the chunk: that would generate it
        if (!biomes.contains(world.getBiomeForCoordsBody(middle))) {
            return Prediction.NONE;
        }
        ReplayRandom random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
        for (int i = 0; i < attempts; i++) {
            if (random.nextInt(chance) == 0) {
                return Prediction.at(middle);
            }
        }
        return Prediction.NONE;
    }

}
