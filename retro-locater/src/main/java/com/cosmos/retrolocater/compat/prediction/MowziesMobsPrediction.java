package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.ChunkGeneratorFlat;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.IChunkGenerator;

import java.util.Random;
import java.util.Set;

/**
 * Mowzie's Mobs structures (1.5.8). Both sit on a grid like vanilla villages: the world is cut into cells, and a
 * random seeded from the cell picks one spot per cell. Then a chance roll and the biome decide.
 * <ul>
 * <li>Ferrous Wroughtnaut chambers (MowzieWorldGenerator, an IWorldGenerator, overworld only): the grid is laid
 * over block coordinates, so only a cell whose spot falls on a chunk corner gets one. The chance rolls on Forge's
 * chunk random; the chamber is then dug into a wall found within 10 blocks, if there is one.</li>
 * <li>Barakoa villages (ServerEventHandler, on PopulateChunkEvent.Pre): the grid is over chunks, and the chance
 * rolls on the chunk generator's populate random, so only for generators that seed it like vanilla does (the
 * overworld, superflat, Biomes O' Plenty). The village needs ground at the chunk's center.</li>
 * </ul>
 * Up to 1.5.6 (in Dungeons, Dragons and Space Shuttles) each mob's config is a static field of ConfigHandler
 * rather than one of ConfigHandler.MOBS, and the chamber reads the Barakoa's dimensions and the Frostmaw's chance
 * instead of its own; both are replayed as written.
 */
public final class MowziesMobsPrediction {

    public static final String WROUGHTNAUT_ID = "mowziesmobs:MowzieWorldGenerator";
    public static final String BARAKOA_ID = "mowziesmobs:ServerEventHandler";

    private static final String MOD_ID = "mowziesmobs";
    private static final String TESTED_VERSION = "1.5.8";

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String WROUGHTNAUT_LOGIC = "d69465de9de7ea30";
    private static final String[] WROUGHTNAUT_METHODS = {
            "com.bobmowzie.mowziesmobs.server.world.MowzieWorldGenerator#generate",
            "com.bobmowzie.mowziesmobs.server.world.MowzieWorldGenerator#canSpawnStructureAtCoords",
            "com.bobmowzie.mowziesmobs.server.world.structure.StructureWroughtnautRoom#tryWroughtChamber"
    };

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String BARAKOA_LOGIC = "d27aefe63ca5a20c";
    private static final String[] BARAKOA_METHODS = {
            "com.bobmowzie.mowziesmobs.server.world.MowzieWorldGenerator#generatePrePopulate",
            "com.bobmowzie.mowziesmobs.server.world.MowzieWorldGenerator#canSpawnStructureAtCoords",
            "com.bobmowzie.mowziesmobs.server.world.structure.StructureBarakoaVillage#generateVillage"
    };

    /**
     * The same methods up to 1.5.6, tested with 1.5.6
     */
    private static final String EARLY_VERSION = "1.5.6";
    private static final String EARLY_WROUGHTNAUT_LOGIC = "655b1bc9ef6a1fe0";
    private static final String EARLY_BARAKOA_LOGIC = "e8fec4726dab90d5";

    private static final String CONFIG = "com.bobmowzie.mowziesmobs.server.config.ConfigHandler";
    private static final String BOP_GENERATOR = "biomesoplenty.common.world.ChunkGeneratorOverworldBOP";

    /**
     * ConfigHandler.MOBS, null up to 1.5.6, where each mob's config is a static field of ConfigHandler
     */
    private final Object mobs;
    private final Class<?> config;
    private final String mob;
    /**
     * Whose config the dimensions and the chance come from: the mob's own, except a 1.5.6 chamber's
     */
    private final String dimensionsMob;
    private final String chanceMob;
    private final String biomesField;
    private final Class<?> spawnHandler;
    private volatile GenerationData data;
    private volatile long dataTime;

    private MowziesMobsPrediction(String mob, String dimensionsMob, String chanceMob, String biomesField) throws ReflectiveOperationException {
        config = Class.forName(CONFIG);
        mobs = isEarly() ? null : config.getField("MOBS").get(null);
        spawnHandler = Class.forName("com.bobmowzie.mowziesmobs.server.spawn.SpawnHandler");
        this.mob = mob;
        this.dimensionsMob = mobs == null ? dimensionsMob : mob;
        this.chanceMob = mobs == null ? chanceMob : mob;
        this.biomesField = biomesField;
        data = new GenerationData(this);
        dataTime = System.currentTimeMillis();
    }

    public static void register() {
        try {
            boolean early = isEarly();
            MowziesMobsPrediction wroughtnaut = new MowziesMobsPrediction("FERROUS_WROUGHTNAUT", "BARAKO", "FROSTMAW", "FERROUS_WROUGHTNAUT_BIOMES");
            Predictions.define(WROUGHTNAUT_ID).matchDistance(40).reliability(Reliability.VERY_LOW).testedWith(MOD_ID, early ? EARLY_VERSION : TESTED_VERSION)
                    .logic(early ? EARLY_WROUGHTNAUT_LOGIC : WROUGHTNAUT_LOGIC, WROUGHTNAUT_METHODS)
                    .possibleIn(wroughtnaut::wroughtnautPossibleIn).register(wroughtnaut::predictWroughtnaut);
            MowziesMobsPrediction barakoa = new MowziesMobsPrediction("BARAKO", "BARAKO", "BARAKO", "BARAKO_BIOMES");
            Predictions.define(BARAKOA_ID).matchDistance(40).reliability(Reliability.HIGH).testedWith(MOD_ID, early ? EARLY_VERSION : TESTED_VERSION)
                    .logic(early ? EARLY_BARAKOA_LOGIC : BARAKOA_LOGIC, BARAKOA_METHODS)
                    .possibleIn(barakoa::barakoaPossibleIn).register(barakoa::predictBarakoa);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Mowzie's Mobs", e);
        }
    }

    /**
     * Up to 1.5.6 there is no ConfigHandler.MOBS
     */
    private static boolean isEarly() {
        try {
            Class.forName(CONFIG).getField("MOBS");
            return false;
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }

    /**
     * A mob's config, ConfigHandler.MOBS.<mob>, or up to 1.5.6 ConfigHandler.<mob>
     */
    private Object mobConfig(String name) throws ReflectiveOperationException {
        return mobs != null ? mobs.getClass().getField(name).get(mobs) : config.getField(name).get(null);
    }

    private static Object generationData(Object mob) throws ReflectiveOperationException {
        return mob.getClass().getField("generationData").get(mob);
    }

    /**
     * MowzieWorldGenerator only builds chambers in dimension 0, whatever the config lists
     */
    private boolean wroughtnautPossibleIn(WorldServer world) {
        GenerationData data = data();
        return world.provider.getDimension() == 0 && data.inDimension(0) && data.frequency > 0 && world.getWorldInfo().isMapFeaturesEnabled()
                && Predictions.mayHaveBiome(world, data::isBiome);
    }

    private boolean barakoaPossibleIn(WorldServer world) {
        GenerationData data = data();
        return data.inDimension(world.provider.getDimension()) && data.frequency > 0 && world.getWorldInfo().isMapFeaturesEnabled()
                && Predictions.mayHaveBiome(world, data::isBiome);
    }

    /**
     * MowzieWorldGenerator#generate in the overworld, then StructureWroughtnautRoom#tryWroughtChamber
     */
    private Prediction predictWroughtnaut(WorldServer world, int chunkX, int chunkZ) {
        GenerationData data = data();
        int x = chunkX * 16;
        int z = chunkZ * 16;
        if (world.provider.getDimension() != 0 || !isGridSpot(world, x, z, data.frequency)
                || !world.getWorldInfo().isMapFeaturesEnabled() || !data.isBiome(Predictions.biomeAt(world, x, z)) || !data.inDimension(0)) {
            return Prediction.NONE;
        }
        Random random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
        return random.nextFloat() > data.chance ? Prediction.NONE : Prediction.at(new BlockPos(x, 0, z));
    }

    /**
     * ServerEventHandler#prePopulateWorld, then StructureBarakoaVillage#generateVillage
     */
    private Prediction predictBarakoa(WorldServer world, int chunkX, int chunkZ) {
        GenerationData data = data();
        if (!isGridSpot(world, chunkX, chunkZ, data.frequency) || !world.getWorldInfo().isMapFeaturesEnabled()) {
            return Prediction.NONE;
        }
        IChunkGenerator generator = world.getChunkProvider().chunkGenerator;
        if (!(generator instanceof ChunkGeneratorOverworld || generator instanceof ChunkGeneratorFlat || BOP_GENERATOR.equals(generator.getClass().getName()))) {
            // Its populate random can't be replayed; at least the dimension and biome rule some out
            return data.inDimension(world.provider.getDimension()) && data.isBiome(Predictions.biomeAt(world, chunkX * 16 + 8, chunkZ * 16 + 8))
                    ? Prediction.UNKNOWN : Prediction.NONE;
        }
        if (populateRandom(world.getSeed(), chunkX, chunkZ).nextFloat() > data.chance) {
            return Prediction.NONE;
        }
        int x = chunkX * 16 + 8;
        int z = chunkZ * 16 + 8;
        if (!data.isBiome(Predictions.biomeAt(world, x, z)) || !data.inDimension(world.provider.getDimension())) {
            return Prediction.NONE;
        }
        return Prediction.at(new BlockPos(x, 0, z));
    }

    /**
     * MowzieWorldGenerator#canSpawnStructureAtCoords: one spot per cell of frequency + 8, at most frequency into it
     */
    private static boolean isGridSpot(WorldServer world, int x, int z, int frequency) {
        if (frequency <= 0) {
            return false;
        }
        int cell = frequency + 8;
        int cellX = (x < 0 ? x - (cell - 1) : x) / cell;
        int cellZ = (z < 0 ? z - (cell - 1) : z) / cell;
        // World#setRandomSeed, without touching the world's own random
        Random random = new Random(cellX * 341873128712L + cellZ * 132897987541L + world.getSeed() + 14357617);
        int spotX = cellX * cell + random.nextInt(cell - 8);
        int spotZ = cellZ * cell + random.nextInt(cell - 8);
        return x == spotX && z == spotZ;
    }

    /**
     * The random vanilla's ChunkGeneratorOverworld#populate seeds and hands to PopulateChunkEvent.Pre
     */
    private static Random populateRandom(long worldSeed, int chunkX, int chunkZ) {
        Random random = new Random(worldSeed);
        long k = random.nextLong() / 2L * 2L + 1L;
        long l = random.nextLong() / 2L * 2L + 1L;
        return new Random(chunkX * k + chunkZ * l ^ worldSeed);
    }

    /**
     * The mob's config, read again every second since Mowzie's config can change in game
     */
    private GenerationData data() {
        if (System.currentTimeMillis() - dataTime > 1000) {
            try {
                data = new GenerationData(this);
            } catch (ReflectiveOperationException e) {
                // Keep the last config that could be read
            }
            dataTime = System.currentTimeMillis();
        }
        return data;
    }

    private static final class GenerationData {

        final int frequency;
        final float chance;
        final int[] dimensions;
        final Set<?> biomes;

        GenerationData(MowziesMobsPrediction prediction) throws ReflectiveOperationException {
            Object data = generationData(prediction.mobConfig(prediction.mob));
            Class<?> type = data.getClass();
            frequency = type.getField("generationFrequency").getInt(data);
            chance = type.getField("generationChance").getFloat(generationData(prediction.mobConfig(prediction.chanceMob)));
            dimensions = (int[]) type.getField("dimensions").get(generationData(prediction.mobConfig(prediction.dimensionsMob)));
            biomes = (Set<?>) prediction.spawnHandler.getField(prediction.biomesField).get(null);
        }

        boolean isBiome(Biome biome) {
            return biomes != null && biomes.contains(biome);
        }

        boolean inDimension(int dimension) {
            for (int allowed : dimensions) {
                if (allowed == dimension) {
                    return true;
                }
            }
            return false;
        }

    }

}
