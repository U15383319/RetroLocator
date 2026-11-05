package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * The Aurorian's three dungeons: the Moon Temple, the Runestone Dungeon and the Darkstone Dungeon. Each sits on a
 * grid of chunks, the generator's own isValidChunkForGen(chunkX, chunkZ, 0, 0) (chunk coordinates plus an offset
 * from the dungeon density config, modulo the spacing), with no seed or terrain involved: the mod's own Dungeon
 * Locator finds them the same way. The chunk generator builds a dungeon a piece at a time as the chunks around that
 * centre populate, so it's complete once they have.
 */
public final class AurorianDungeonPrediction implements ChunkPredictor {

    public static final String MOON_TEMPLE_ID = "theaurorian:MoonTempleWorldGenerator";
    public static final String RUNESTONE_ID = "theaurorian:RunestoneTowerWorldGenerator";
    public static final String DARKSTONE_ID = "theaurorian:DarkstoneDungeonWorldGenerator";

    private static final String MOD_ID = "theaurorian";
    private static final String TESTED_VERSION = "1.12.2-Release";
    private static final String PACKAGE = "com.shiroroku.theaurorian.World.Structures.";
    private static final String POPULATE = "com.shiroroku.theaurorian.World.AurorianChunkGenerator#func_185931_b";

    private static final String MOON_TEMPLE_LOGIC = "ccafb52769cc8ebd";
    private static final String RUNESTONE_LOGIC = "f82a28ca34006760";
    private static final String DARKSTONE_LOGIC = "75bf3d757885f301";

    private final Object generator;
    private final Method isValidChunkForGen;
    private final Field enabled;
    private final Field dimension;

    private AurorianDungeonPrediction(String generatorClass, String enabledField) throws ReflectiveOperationException {
        Class<?> type = Class.forName(PACKAGE + generatorClass);
        generator = type.getConstructor().newInstance();
        isValidChunkForGen = type.getMethod("isValidChunkForGen", int.class, int.class, int.class, int.class);
        enabled = type.getField(enabledField);
        dimension = Class.forName("com.shiroroku.theaurorian.AurorianConfig").getField("Config_AurorianDimID");
    }

    public static void register() {
        // A dungeon spans its centre chunk and a few around it, merged into one record as they populate; the Darkstone
        // Dungeon's tunnels run up to 6 chunks out
        register(MOON_TEMPLE_ID, "MoonTempleWorldGenerator", "GENERATE_TEMPLES", MOON_TEMPLE_LOGIC, "generateTemple", 3);
        register(RUNESTONE_ID, "RunestoneTowerWorldGenerator", "GENERATE_TOWERS", RUNESTONE_LOGIC, "generateTower", 1);
        register(DARKSTONE_ID, "DarkstoneDungeonWorldGenerator", "GENERATE_DUNGEON", DARKSTONE_LOGIC, "generateDungeon", 5);
    }

    private static void register(String id, String generatorClass, String enabledField, String logic, String build, int chunks) {
        try {
            AurorianDungeonPrediction prediction = new AurorianDungeonPrediction(generatorClass, enabledField);
            Predictions.define(id).matchDistance(16 * (chunks + 2)).settleRadius(chunks).reliability(Reliability.EXACT)
                    .testedWith(MOD_ID, TESTED_VERSION)
                    .logic(logic, POPULATE, PACKAGE + generatorClass + "#isValidChunkForGen", PACKAGE + generatorClass + "#" + build)
                    .possibleIn(prediction::canGenerateIn).register(prediction);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("The Aurorian", e);
        }
    }

    /**
     * Only the Aurorian's chunk generator places them, and each can be switched off in the config
     */
    private boolean canGenerateIn(WorldServer world) {
        try {
            return enabled.getBoolean(null) && world.provider.getDimension() == dimension.getInt(null);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        try {
            if (!(Boolean) isValidChunkForGen.invoke(generator, chunkX, chunkZ, 0, 0)) {
                return Prediction.NONE;
            }
            return Prediction.at(new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8));
        } catch (ReflectiveOperationException e) {
            return Prediction.NONE;
        }
    }

}
