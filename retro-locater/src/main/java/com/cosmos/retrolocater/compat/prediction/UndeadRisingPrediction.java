package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Fish's Undead Rising's small cemeteries and desert tombs, from its StructureGenerator, an IWorldGenerator rolling
 * Forge's random for the chunk, by the biome in the middle of the chunk:
 * <ol>
 * <li>outside hills, in its cemetery dimensions: one roll; on a hit, a small cemetery around the chunk's middle if the
 * ground there is solid (terrain, so not known before generating; building it rolls more). Only predicted where its
 * builder is the one from 1.3.2 to 1.4.2: later ones (1.6.2 at least) check the block above the first air block for
 * soil, so they never build anything</li>
 * <li>its water mobs, which only roll in wet biomes</li>
 * <li>in its dimensions, in hot, dry, sandy biomes (the roll comes first, the biome check after it): one roll; on a
 * hit, a desert tomb centred on the chunk if the ground is sand (terrain again)</li>
 * </ol>
 * A desert tomb is never in a wet biome, so the water mobs never shift its roll; only a cemetery hit in the same
 * chunk does, which then leaves the tomb unknown.
 */
public final class UndeadRisingPrediction {

    private static final String MOD_ID = "mod_lavacow";
    public static final String CEMETERY = MOD_ID + ":WorldGenCemeterySmall";
    public static final String DESERT_TOMB = MOD_ID + ":desert_tomb";
    private static final String TESTED_VERSION = "1.6.2";
    private static final String TESTED_LOGIC = "7ac893fad65b83ed";
    /**
     * 1.3.2 to 1.4.2 (Rebirth of the Night, MC Eternal, Dregora): the water mobs lack a swamp skin, which rolls nothing
     */
    private static final String LOGIC_1_3_2 = "03f381365c053b9f";
    private static final String[] METHODS = {"com.Fishmod.mod_LavaCow.worldgen.StructureGenerator#generate",
            "com.Fishmod.mod_LavaCow.worldgen.WorldGenAquaMob#func_180709_b"};

    private static final String CEMETERY_TESTED_VERSION = "1.4.2";
    private static final String[] CEMETERY_BUILDER = {"com.Fishmod.mod_LavaCow.worldgen.WorldGenCemeterySmall#func_180709_b",
            "com.Fishmod.mod_LavaCow.worldgen.WorldGenCemeterySmall#Gen_Cemetery"};
    private static final String BUILDER = "com.Fishmod.mod_LavaCow.worldgen.WorldGenCemeterySmall#Gen_Cemetery";
    /**
     * Where it builds, as 1.3.2 to 1.4.2 have it (the one that does build): in a real installation, and in a
     * development one, where the tombstone's inherited getDefaultState keeps its readable name
     */
    private static final Set<String> WORKING_BUILDERS = new HashSet<>(Arrays.asList("c8c6d4addffa792a", "8e4028ec0cd6341f"));
    /**
     * The generator and that builder together, in 1.4.2 (and 1.3.2 and 1.4.0)
     */
    private static final String CEMETERY_TESTED_LOGIC = "f12da10473540e07";

    private final Field generateCemetery;
    private final Field cemeteryRate;
    private final Field generateTomb;
    private final Field tombRate;
    private final Method cemeteryDimension;
    private final Method dimension;

    private UndeadRisingPrediction() throws ReflectiveOperationException {
        Class<?> config = Class.forName("com.Fishmod.mod_LavaCow.client.Modconfig");
        generateCemetery = config.getField("Generate_Cemetery");
        cemeteryRate = config.getField("SpawnRate_Cemetery");
        generateTomb = config.getField("Generate_Desert_Tomb");
        tombRate = config.getField("SpawnRate_Desert_Tomb");
        Class<?> spawn = Class.forName("com.Fishmod.mod_LavaCow.core.SpawnUtil");
        cemeteryDimension = spawn.getMethod("isAllowedDimensionCemetery", int.class);
        dimension = spawn.getMethod("isAllowedDimension", int.class);
    }

    public static void register() {
        try {
            UndeadRisingPrediction prediction = new UndeadRisingPrediction();
            if (WORKING_BUILDERS.contains(LogicFingerprint.of(BUILDER))) {
                String[] methods = Arrays.copyOf(METHODS, METHODS.length + CEMETERY_BUILDER.length);
                System.arraycopy(CEMETERY_BUILDER, 0, methods, METHODS.length, CEMETERY_BUILDER.length);
                // A few graves around the chunk's middle
                Predictions.define(CEMETERY).matchDistance(24).settleRadius(1).reliability(Reliability.MEDIUM)
                        .testedWith(MOD_ID, CEMETERY_TESTED_VERSION).logic(CEMETERY_TESTED_LOGIC, methods)
                        .possibleIn(prediction::cemeteriesIn).register(prediction::predictCemetery);
            }
            Predictions.define(DESERT_TOMB).matchDistance(32).settleRadius(1).reliability(Reliability.HIGH)
                    .testedWith(MOD_ID, TESTED_VERSION).logic(TESTED_LOGIC, METHODS)
                    .sameLogicAs(LOGIC_1_3_2).possibleIn(prediction::tombsIn).register(prediction::predict);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Fish's Undead Rising", e);
        }
    }

    private boolean cemeteriesIn(WorldServer world) {
        try {
            return generateCemetery.getBoolean(null) && (Boolean) cemeteryDimension.invoke(null, world.provider.getDimension());
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private boolean tombsIn(WorldServer world) {
        try {
            return generateTomb.getBoolean(null) && (Boolean) dimension.invoke(null, world.provider.getDimension())
                    && world.provider.hasSkyLight() && !world.provider.isNether();
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private Prediction predictCemetery(WorldServer world, int chunkX, int chunkZ) {
        BlockPos middle = new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8);
        try {
            return !has(world.getBiomeForCoordsBody(middle), Type.HILLS)
                    && ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ).nextInt(cemeteryRate.getInt(null) + 1) == 0
                    ? Prediction.at(middle) : Prediction.NONE;
        } catch (ReflectiveOperationException e) {
            return Prediction.NONE;
        }
    }

    private Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        BlockPos middle = new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8);
        // The biome map, not the chunk: that would generate it
        Biome biome = world.getBiomeForCoordsBody(middle);
        if (!(has(biome, Type.SANDY) && has(biome, Type.DRY) && has(biome, Type.HOT))) {
            return Prediction.NONE;
        }
        try {
            ReplayRandom random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
            if (cemeteriesIn(world) && !has(biome, Type.HILLS) && random.nextInt(cemeteryRate.getInt(null) + 1) == 0) {
                // Whether a cemetery was tried, and how many rolls that took, depends on the ground
                return Prediction.UNKNOWN;
            }
            return tombsIn(world) && random.nextInt(tombRate.getInt(null) + 1) == 0 ? Prediction.at(middle) : Prediction.NONE;
        } catch (ReflectiveOperationException e) {
            return Prediction.NONE;
        }
    }

    private static boolean has(Biome biome, Type type) {
        return BiomeDictionary.hasType(biome, type);
    }

}
