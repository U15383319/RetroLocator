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
 * <p>
 * The release of May 2021 (in MC Eternal) is the same code under other names: package com.elseytd.theaurorian
 * instead of com.shiroroku.theaurorian, TAWorldGenerator_MoonTemple instead of MoonTempleWorldGenerator and so on.
 * Its dungeons are recorded under those class names, so they are predicted under them too.
 */
public final class AurorianDungeonPrediction implements ChunkPredictor {

    private static final String MOD_ID = "theaurorian";
    /**
     * Both versions report this
     */
    private static final String TESTED_VERSION = "1.12.2-Release";

    /**
     * The names in one version of the mod
     */
    private static final class Names {

        final String root;
        final String chunkGenerator;
        final String config;
        final String moonTemple, runestone, darkstone;

        Names(String root, String chunkGenerator, String config, String moonTemple, String runestone, String darkstone) {
            this.root = root;
            this.chunkGenerator = chunkGenerator;
            this.config = config;
            this.moonTemple = moonTemple;
            this.runestone = runestone;
            this.darkstone = darkstone;
        }

        String structures() {
            return root + ".World.Structures.";
        }

        String populate() {
            return root + ".World." + chunkGenerator + "#func_185931_b";
        }
    }

    private static final Names CURRENT = new Names("com.shiroroku.theaurorian", "AurorianChunkGenerator", "AurorianConfig",
            "MoonTempleWorldGenerator", "RunestoneTowerWorldGenerator", "DarkstoneDungeonWorldGenerator");
    private static final Names MAY_2021 = new Names("com.elseytd.theaurorian", "TAChunkGenerator", "TAConfig",
            "TAWorldGenerator_MoonTemple", "TAWorldGenerator_Runestone_Tower", "TAWorldGenerator_DarkstoneDungeon");

    /**
     * Fingerprints in 1.2, and of the same methods in the May 2021 release (read and found to decide the same way;
     * they differ in the class names alone)
     */
    private static final String MOON_TEMPLE_LOGIC = "ccafb52769cc8ebd";
    private static final String RUNESTONE_LOGIC = "f82a28ca34006760";
    private static final String DARKSTONE_LOGIC = "75bf3d757885f301";
    private static final String MOON_TEMPLE_MAY_2021_LOGIC = "842c31271d2cb882";
    private static final String RUNESTONE_MAY_2021_LOGIC = "1e6f61ee1d18ed0b";
    private static final String DARKSTONE_MAY_2021_LOGIC = "89489015a467a2dc";

    private final Object generator;
    private final Method isValidChunkForGen;
    private final Field enabled;
    private final Field dimension;

    private AurorianDungeonPrediction(Names names, String generatorClass, String enabledField) throws ReflectiveOperationException {
        Class<?> type = Class.forName(names.structures() + generatorClass);
        generator = type.getConstructor().newInstance();
        isValidChunkForGen = type.getMethod("isValidChunkForGen", int.class, int.class, int.class, int.class);
        enabled = type.getField(enabledField);
        dimension = Class.forName(names.root + "." + names.config).getField("Config_AurorianDimID");
    }

    /**
     * The names of the version loaded
     */
    private static Names names() {
        try {
            Class.forName(CURRENT.root + "." + CURRENT.config, false, AurorianDungeonPrediction.class.getClassLoader());
            return CURRENT;
        } catch (ClassNotFoundException e) {
            return MAY_2021;
        }
    }

    public static void register() {
        Names names = names();
        // A dungeon spans its centre chunk and a few around it, merged into one record as they populate; the Darkstone
        // Dungeon's tunnels run up to 6 chunks out
        register(names, names.moonTemple, "GENERATE_TEMPLES", MOON_TEMPLE_LOGIC, MOON_TEMPLE_MAY_2021_LOGIC, "generateTemple", 3);
        register(names, names.runestone, "GENERATE_TOWERS", RUNESTONE_LOGIC, RUNESTONE_MAY_2021_LOGIC, "generateTower", 1);
        register(names, names.darkstone, "GENERATE_DUNGEON", DARKSTONE_LOGIC, DARKSTONE_MAY_2021_LOGIC, "generateDungeon", 5);
    }

    private static void register(Names names, String generatorClass, String enabledField, String logic, String may2021Logic, String build, int chunks) {
        try {
            AurorianDungeonPrediction prediction = new AurorianDungeonPrediction(names, generatorClass, enabledField);
            Predictions.define(MOD_ID + ":" + generatorClass).matchDistance(16 * (chunks + 2)).settleRadius(chunks).reliability(Reliability.EXACT)
                    .testedWith(MOD_ID, TESTED_VERSION)
                    .logic(logic, names.populate(), names.structures() + generatorClass + "#isValidChunkForGen", names.structures() + generatorClass + "#" + build)
                    .sameLogicAs(may2021Logic)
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
