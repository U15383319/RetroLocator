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

    private static final String BOP_GENERATOR = "biomesoplenty.common.world.ChunkGeneratorOverworldBOP";

    private final Object mobs;
    private final String mob;
    private final String biomesField;
    private final Class<?> spawnHandler;
    private volatile GenerationData data;
    private volatile long dataTime;

    private MowziesMobsPrediction(String mob, String biomesField) throws ReflectiveOperationException {
        mobs = Class.forName("com.bobmowzie.mowziesmobs.server.config.ConfigHandler").getField("MOBS").get(null);
        spawnHandler = Class.forName("com.bobmowzie.mowziesmobs.server.spawn.SpawnHandler");
        this.mob = mob;
        this.biomesField = biomesField;
        data = new GenerationData(this);
        dataTime = System.currentTimeMillis();
    }

    public static void register() {
        try {
            MowziesMobsPrediction wroughtnaut = new MowziesMobsPrediction("FERROUS_WROUGHTNAUT", "FERROUS_WROUGHTNAUT_BIOMES");
            Predictions.define(WROUGHTNAUT_ID).matchDistance(40).reliability(Reliability.VERY_LOW).testedWith(MOD_ID, TESTED_VERSION).logic(WROUGHTNAUT_LOGIC, WROUGHTNAUT_METHODS)
                    .possibleIn(wroughtnaut::wroughtnautPossibleIn).register(wroughtnaut::predictWroughtnaut);
            MowziesMobsPrediction barakoa = new MowziesMobsPrediction("BARAKO", "BARAKO_BIOMES");
            Predictions.define(BARAKOA_ID).matchDistance(40).reliability(Reliability.HIGH).testedWith(MOD_ID, TESTED_VERSION).logic(BARAKOA_LOGIC, BARAKOA_METHODS)
                    .possibleIn(barakoa::barakoaPossibleIn).register(barakoa::predictBarakoa);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Mowzie's Mobs", e);
        }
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
            Object mob = prediction.mobs.getClass().getField(prediction.mob).get(prediction.mobs);
            Object data = mob.getClass().getField("generationData").get(mob);
            Class<?> type = data.getClass();
            frequency = type.getField("generationFrequency").getInt(data);
            chance = type.getField("generationChance").getFloat(data);
            dimensions = (int[]) type.getField("dimensions").get(data);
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
