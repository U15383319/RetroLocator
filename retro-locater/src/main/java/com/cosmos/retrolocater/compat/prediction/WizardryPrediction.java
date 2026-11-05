package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Electroblob's Wizardry structures (4.3): wizard towers, obelisks, shrines, and library ruins above and below
 * ground. Each is an IWorldGenerator (WorldGenWizardryStructure#generate) that reseeds Forge's chunk random with its
 * next long plus a constant of its own, rolls 1 in its rarity (surface libraries also need a forest, jungle or swamp
 * at the chunk's south-east corner), picks a template, a rotation and a mirror, then tries up to 10 random spots in
 * the chunk. The first spot is predicted exactly; the terrain decides whether one of the 10 suits it (flat enough
 * ground with little water on the surface, a solid floor with an opening for the underground library).
 * The tiers and fingerprints are from testing 4.3.19.
 */
public final class WizardryPrediction implements ChunkPredictor {

    private static final String MOD_ID = "ebwizardry";
    private static final String TESTED_VERSION = "4.3.19";
    private static final String PACKAGE = "electroblob.wizardry.worldgen.";
    private static final List<BiomeDictionary.Type> LIBRARY_BIOMES = Arrays.asList(BiomeDictionary.Type.FOREST, BiomeDictionary.Type.JUNGLE, BiomeDictionary.Type.SWAMP);

    private final String generator;
    private final long seedModifier;
    private final String dimensions;
    private final String rarity;
    private final String files;
    private final boolean tower;
    private final int mirrors;
    private final boolean underground;
    private final List<BiomeDictionary.Type> biomes;
    private final Reflect config;
    private volatile Settings settings;
    private volatile long settingsTime;

    private WizardryPrediction(String generator, long seedModifier, String dimensions, String rarity, String files, boolean tower, int mirrors,
                               boolean underground, List<BiomeDictionary.Type> biomes) throws ReflectiveOperationException {
        this.generator = generator;
        this.seedModifier = seedModifier;
        this.dimensions = dimensions;
        this.rarity = rarity;
        this.files = files;
        this.tower = tower;
        this.mirrors = mirrors;
        this.underground = underground;
        this.biomes = biomes;
        config = Reflect.staticObject("electroblob.wizardry.Wizardry", "settings");
        settings = new Settings(this);
        settingsTime = System.currentTimeMillis();
    }

    public static void register() {
        try {
            define(new WizardryPrediction("WorldGenWizardTower", 10473957L, "towerDimensions", "towerRarity", "towerFiles", true, 2, false,
                    Collections.emptyList()), Reliability.MEDIUM, "53ceff5c442c1f78");
            define(new WizardryPrediction("WorldGenObelisk", 19348242L, "obeliskDimensions", "obeliskRarity", "obeliskFiles", false, 1, false,
                    Collections.emptyList()), Reliability.HIGH, "4ba9232603ce32f1");
            define(new WizardryPrediction("WorldGenShrine", 17502749L, "shrineDimensions", "shrineRarity", "shrineFiles", false, 2, false,
                    Collections.emptyList()), Reliability.MEDIUM, "e80c29712312a8e4");
            define(new WizardryPrediction("WorldGenLibraryRuins", 10149523L, "libraryDimensions", "libraryRarity", "libraryFiles", false, 2, false,
                    LIBRARY_BIOMES), Reliability.HIGH, "d18d7f105154463a");
            define(new WizardryPrediction("WorldGenUndergroundLibraryRuins", 13012834L, "libraryDimensions", "libraryRarity", "undergroundLibraryFiles",
                    false, 2, true, Collections.emptyList()), Reliability.VERY_LOW, "892b12f6bf5de5a7");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Electroblob's Wizardry", e);
        }
    }

    private static void define(WizardryPrediction prediction, Reliability reliability, String testedLogic) {
        String surface = prediction.underground ? "WorldGenUndergroundStructure#attemptPosition" : "WorldGenSurfaceStructure#attemptPosition";
        Predictions.define(MOD_ID + ":" + prediction.generator).reach(24).reliability(reliability).testedWith(MOD_ID, TESTED_VERSION)
                .logic(testedLogic, PACKAGE + "WorldGenWizardryStructure#generate", PACKAGE + prediction.generator + "#canGenerate",
                        PACKAGE + prediction.generator + "#getStructureFile", PACKAGE + surface)
                .possibleIn(prediction::canGenerateIn).register(prediction);
    }

    /**
     * The conditions of canGenerate that don't depend on the chunk: structures enabled for the world, the dimension
     * listed, a rarity set, and for surface libraries a biome they take
     */
    private boolean canGenerateIn(WorldServer world) {
        Settings settings = settings();
        return world.getWorldInfo().isMapFeaturesEnabled() && settings.rarity > 0 && settings.files > 0 && settings.inDimension(world.provider.getDimension())
                && (biomes.isEmpty() || Predictions.mayHaveBiome(world, this::takesBiome));
    }

    private boolean takesBiome(Biome biome) {
        for (BiomeDictionary.Type type : BiomeDictionary.getTypes(biome)) {
            if (biomes.contains(type)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        if (!canGenerateIn(world)) {
            return Prediction.NONE;
        }
        Settings settings = settings();
        ReplayRandom random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
        random.setSeed(random.nextLong() + seedModifier);
        // canGenerate: the biome check comes first but rolls nothing, so it can wait for a hit
        if (random.nextInt(settings.rarity) != 0
                || !biomes.isEmpty() && !takesBiome(Predictions.biomeAt(world, chunkX * 16 + 16, chunkZ * 16 + 16))) {
            return Prediction.NONE;
        }
        // getStructureFile: towers with an evil wizard come from their own list
        if (tower && random.nextDouble() < settings.evilWizardChance) {
            if (settings.chestFiles <= 0) {
                return Prediction.NONE;
            }
            random.nextInt(settings.chestFiles);
        } else {
            random.nextInt(settings.files);
        }
        // Rotation and mirror
        random.nextInt(4);
        random.nextInt(mirrors);
        // The first spot attemptPosition tries: a template centred on a random block of the chunk, offset by 8
        int x = (chunkX << 4) + random.nextInt(16) + 8;
        int y = underground ? 20 + random.nextInt(40) : 0;
        int z = (chunkZ << 4) + random.nextInt(16) + 8;
        return Prediction.at(new BlockPos(x, y, z));
    }

    private Settings settings() {
        if (System.currentTimeMillis() - settingsTime > 1000) {
            try {
                settings = new Settings(this);
            } catch (ReflectiveOperationException e) {
                // Keep the last settings that could be read
            }
            settingsTime = System.currentTimeMillis();
        }
        return settings;
    }

    private static final class Settings {

        final int[] dimensions;
        final int rarity;
        final int files;
        final int chestFiles;
        final double evilWizardChance;

        Settings(WizardryPrediction prediction) throws ReflectiveOperationException {
            Reflect config = prediction.config;
            dimensions = config.ints(prediction.dimensions);
            rarity = config.integer(prediction.rarity);
            files = config.length(prediction.files);
            chestFiles = prediction.tower ? config.length("towerWithChestFiles") : 0;
            evilWizardChance = prediction.tower ? config.real("evilWizardChance") : 0;
        }

        boolean inDimension(int dimension) {
            for (int listed : dimensions) {
                if (listed == dimension) {
                    return true;
                }
            }
            return false;
        }

    }

}
