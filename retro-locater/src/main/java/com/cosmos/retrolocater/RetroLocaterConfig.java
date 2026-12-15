package com.cosmos.retrolocater;

import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.util.GlobList;
import net.minecraftforge.common.config.Configuration;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Forge 1.7.10 Configuration wrapper mirroring the 1.12.2 RetroLocaterConfig layout.
 */
public final class RetroLocaterConfig {

    public static final General general = new General();
    public static final MapGen mapGenStructures = new MapGen();
    public static final WorldGenerators worldGenerators = new WorldGenerators();
    public static final Biomes biomes = new Biomes();
    public static final Poi poi = new Poi();
    public static final Compat compat = new Compat();

    private static Configuration config;
    private static final List<String> compatDisabled = new CopyOnWriteArrayList<>();
    private static volatile GlobList disabledStructureGlobs;
    private static volatile GlobList disabledGeneratorGlobs;
    private static volatile GlobList forcedGeneratorGlobs;
    private static volatile GlobList disabledPredictionGlobs;

    private RetroLocaterConfig() {
    }

    public static Configuration getConfig() {
        return config;
    }

    public static void load(File file) {
        config = new Configuration(file);
        sync();
    }

    public static void sync() {
        if (config == null) {
            return;
        }
        try {
            config.load();
            general.disabledStructures = config.getStringList("disabledStructures", "general",
                    new String[]{"twilightforest:no_feature", "TwilightForest:TFFeature"},
                    "Structure ids that are never located or recorded. Case-insensitive, '*' is a wildcard.");

            mapGenStructures.enabled = config.getBoolean("enabled", "mapGenStructures", true,
                    "Discover MapGenStructure instances as they generate and replay them for /locate.");

            worldGenerators.enabled = config.getBoolean("enabled", "worldGenerators", true,
                    "Record structures placed by IWorldGenerators, Forge terrain event listeners, and mod WorldGenerators.");
            worldGenerators.minBlocks = config.getInt("minBlocks", "worldGenerators", 48, 1, 100000,
                    "Minimum number of structural blocks one generator must place in one call to count as a structure.");
            worldGenerators.minDensity = config.getFloat("minDensity", "worldGenerators", 0.08F, 0.0F, 1.0F,
                    "Minimum ratio of structural blocks to bounding box volume.");
            worldGenerators.largeStructureBlocks = config.getInt("largeStructureBlocks", "worldGenerators", 2000, 1, 1000000,
                    "Steps placing at least this many structural blocks count as a structure whatever their density.");
            worldGenerators.disabledGenerators = config.getStringList("disabledGenerators", "worldGenerators",
                    new String[]{
                            "thaumcraft:WorldGenGreatwoodTrees",
                            "thaumcraft:WorldGenSilverwoodTrees",
                            "thaumcraft:WorldGenBigMagicTree",
                            "twilightforest:TFGen*",
                            "etfuturum:WorldGenDeepslateLayerBlob",
                            "etfuturum:EtFuturumWorldGenerator",
                            "Natura:CloudGen",
                            "Natura:*Tree*",
                            "Natura:*Glowshroom*",
                            "BiomesOPlenty:SpringForcedGenerator",
                            "BiomesOPlenty:WorldGenBoneSpine",
                            "BiomesOPlenty:WorldGenBOPBigMushroom",
                            "BiomesOPlenty:WorldGenLakes*",
                            "BiomesOPlenty:*Tree*",
                            "BiomesOPlenty:*Plant*",
                            "BiomesOPlenty:*Flower*",
                            "BiomesOPlenty:*Grass*",
                            "BiomesOPlenty:WorldGenBOPTaiga*",
                            "BiomesOPlenty:WorldGenRedwood*",
                            "BiomesOPlenty:WorldGenRainforest*",
                            "BiomesOPlenty:WorldGenSacredOak*",
                            "BiomesOPlenty:WorldGenCypress*",
                            "BiomesOPlenty:WorldGenJacaranda*",
                            "BiomesOPlenty:WorldGenFir*",
                            "BiomesOPlenty:WorldGenPalm*",
                            "BiomesOPlenty:WorldGenWillow*",
                            "BiomesOPlenty:WorldGenMangrove*",
                            "BiomesOPlenty:WorldGenEucalyptus*",
                            "BiomesOPlenty:WorldGenPine*",
                            "BiomesOPlenty:WorldGenBrush*",
                            "BiomesOPlenty:WorldGenDead*",
                            "erebus:WorldGen*Tree*",
                            "erebus:WorldGenAmber*",
                            "erebus:WorldGenErebusMinable",
                            "erebus:WorldGenGasVents",
                            "erebus:WorldGenMire",
                            "erebus:WorldGenPonds",
                            "erebus:WorldGenQuickSand",
                            "erebus:WorldGenRedGem",
                            "erebus:WorldGenRotten*",
                            "erebus:WorldGenSavannahRock",
                            "erebus:WorldGenScorchedWood",
                            "erebus:WorldGenSwampWater",
                            "erebus:WorldGenAlgae",
                            "erebus:WorldGenBamboo",
                            "erebus:WorldGen*Mushroom*",
                            "erebus:WorldGenGiantFlowers",
                            "erebus:WorldGenMelon",
                            "erebus:WorldGen*Patch",
                            "erebus:WorldGenSwampBush",
                            "erebus:WorldGenTurnips",
                            "erebus:WorldGenVinesErebus",
                            "aether:AetherGen*Tree*",
                            "aether:AetherGenClouds",
                            "aether:AetherGenFlowers",
                            "aether:AetherGenLakes",
                            "aether:AetherGenLiquids",
                            "HardcoreEnderExpansion:WorldGenBlob",
                            "HardcoreEnderExpansion:WorldGenEndPowderOre",
                            "HardcoreEnderExpansion:WorldGenEndiumOre",
                            "HardcoreEnderExpansion:WorldGenObsidianSpike",
                            "HardcoreEnderExpansion:WorldGenEnergyCluster",
                            "HardcoreEnderExpansion:WorldGenMeteoroid",
                            "divinerpg:*Tree*",
                            "divinerpg:Tree*",
                            "divinerpg:WorldGenLights*",
                            "divinerpg:WorldGenOres",
                            "divinerpg:WorldGenModDoublePlant",
                            "divinerpg:WorldGenVetheanFlower",
                            "divinerpg:WorldGenWildwoodWater",
                            "divinerpg:WorldGenMortumStone",
                            "divinerpg:WorldGenLayer*",
                            "divinerpg:WorldGenCone*",
                            "GalacticraftCore:WorldGenMinableMeta",
                            "chisel:GeneratorChisel",
                            "Magneticraft:WorldGenManagerMg",
                            "MrTJPCoreMod:WorldGenCaveReformer",
                            "CoFHCore:WorldGenMinableCluster",
                            "CoFHCore:WorldHandler",
                            "Thaumcraft:ThaumcraftWorldGenerator"
                    },
                    "Generators to ignore by structure id (modid:ClassName) or class name. '*' is a wildcard.");
            worldGenerators.forcedGenerators = config.getStringList("forcedGenerators", "worldGenerators",
                    new String[]{"tconstruct:SlimeIslandGen"},
                    "Generators whose every non-air block counts, including natural terrain blocks.");
            worldGenerators.logCandidates = config.getBoolean("logCandidates", "worldGenerators", false,
                    "Log every generation step that placed structural blocks to help tune thresholds.");

            biomes.searchRadius = config.getInt("searchRadius", "biomes", 6400, 64, 100000,
                    "How far /locate biome searches, in blocks.");
            biomes.listRadius = config.getInt("listRadius", "biomes", 2048, 64, 16000,
                    "How far /retrolocate biome list samples around you, in blocks.");

            poi.enabled = config.getBoolean("enabled", "poi", true,
                    "Keep track of nether portals, mob spawners, and newly generated unopened loot chests for /locate poi.");
            poi.searchRadius = config.getInt("searchRadius", "poi", 256, 16, 30000,
                    "How far /locate poi searches, in blocks.");
            poi.trackWorldGenChests = config.getBoolean("trackWorldGenChests", "poi", true,
                    "Also mark non-empty chests placed during chunk population as unopened loot chests (fallback for mods that bypass ChestGenHooks).");

            compat.twilightForest = config.getBoolean("twilightForest", "compat", true,
                    "Locate Twilight Forest major features directly from TFFeature's deterministic grid (exact, unexplored included).");
            compat.battleTowers = config.getBoolean("battleTowers", "compat", true,
                    "Locate Battle Towers from AtomicStryker's WorldGenHandler tower list (includes towers generated before install).");
            compat.ruins = config.getBoolean("ruins", "compat", true,
                    "Locate AtomicStryker's Ruins by template name from RuinGenerator / RuinsPositionsFile.txt (includes ruins generated before install).");
            compat.ancientWarfare = config.getBoolean("ancientWarfare", "compat", true,
                    "Locate Ancient Warfare 2 structures by template name from AWGameData StructureMap (includes structures generated before install).");
            compat.recurrentComplex = config.getBoolean("recurrentComplex", "compat", true,
                    "Locate Recurrent Complex structures by name from WorldStructureGenerationData.");
            compat.recurrentComplexDecorations = config.getBoolean("recurrentComplexDecorations", "compat", false,
                    "Also list Recurrent Complex decorations (trees, mushrooms, saplings).");
            compat.ae2Meteorites = config.getBoolean("ae2Meteorites", "compat", true,
                    "Locate generated Applied Energistics 2 meteorites from AE2's own SpawnData (includes meteorites generated before install).");
            compat.galacticraft = config.getBoolean("galacticraft", "compat", true,
                    "Locate Galacticraft Moon/Mars dungeons from MapGenDungeon's deterministic 44x44 chunk grid (exact, unexplored included).");
            compat.villagePieces = config.getBoolean("villagePieces", "compat", true,
                    "Locate pieces other mods add to vanilla villages via VillagerRegistry (exact, unexplored included).");
            compat.predictStructures = config.getBoolean("predictStructures", "compat", true,
                    "Predict where structures of supported 1.7.10 mods generate from seed/biomes (Roguelike, Doomlike, Tinkers, Thaumcraft 4, Chocolate Quest, AE2 meteorites).");
            compat.disabledPredictions = config.getStringList("disabledPredictions", "compat",
                    new String[0],
                    "Predicted structures to leave out by id; '*' is a wildcard.");
            compat.playerChoice = config.getBoolean("playerChoice", "compat", true,
                    "Whether players may choose search mode (default|predict|confirm|generated) in /locate structure.");
            compat.choiceOperatorsOnly = config.getBoolean("choiceOperatorsOnly", "compat", false,
                    "With playerChoice, only operators (permission level 2) may choose search mode.");
            compat.confirmMaxSeconds = config.getInt("confirmMaxSeconds", "compat", 20, 1, 300,
                    "How long CONFIRM mode keeps generating chunks before giving up, in seconds.");
            compat.confirmMaxCandidates = config.getInt("confirmMaxCandidates", "compat", 64, 1, 256,
                    "Maximum predicted candidates CONFIRM mode checks before giving up.");
            compat.confirmMillisPerTick = config.getInt("confirmMillisPerTick", "compat", 20, 1, 50,
                    "Server tick budget for CONFIRM mode chunk generation, in milliseconds.");
            compat.predictionSearchRadius = config.getInt("predictionSearchRadius", "compat", 4096, 256, 32000,
                    "How far replayed/predicted structures are searched for, in blocks.");

            String[] exactModes = {"PREDICT", "GENERATED"};
            String[] predModes = {"PREDICT", "CONFIRM", "GENERATED"};
            compat.searchByReliability.exact = parseMode(config.getString("exact", "compat.searchByReliability", "PREDICT",
                    "Search mode for exact structures: PREDICT or GENERATED.", exactModes), SearchMode.PREDICT);
            compat.searchByReliability.high = parseMode(config.getString("high", "compat.searchByReliability", "PREDICT",
                    "Search mode for high-reliability predictions: PREDICT, CONFIRM or GENERATED.", predModes), SearchMode.PREDICT);
            compat.searchByReliability.medium = parseMode(config.getString("medium", "compat.searchByReliability", "PREDICT",
                    "Search mode for medium-reliability predictions: PREDICT, CONFIRM or GENERATED.", predModes), SearchMode.PREDICT);
            compat.searchByReliability.low = parseMode(config.getString("low", "compat.searchByReliability", "GENERATED",
                    "Search mode for low-reliability predictions: PREDICT, CONFIRM or GENERATED.", predModes), SearchMode.GENERATED);
            compat.searchByReliability.veryLow = parseMode(config.getString("very_low", "compat.searchByReliability", "GENERATED",
                    "Search mode for very_low-reliability predictions: PREDICT, CONFIRM or GENERATED.", predModes), SearchMode.GENERATED);
            compat.searchByReliability.unknown = parseMode(config.getString("unknown", "compat.searchByReliability", "GENERATED",
                    "Search mode for unknown-reliability predictions: PREDICT, CONFIRM or GENERATED.", predModes), SearchMode.GENERATED);
        } finally {
            if (config.hasChanged()) {
                config.save();
            }
            invalidateCaches();
        }
    }

    private static SearchMode parseMode(String raw, SearchMode fallback) {
        if (raw == null) {
            return fallback;
        }
        try {
            return SearchMode.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    public static void disableForCompat(String pattern) {
        if (!compatDisabled.contains(pattern)) {
            compatDisabled.add(pattern);
            invalidateCaches();
        }
    }

    public static void invalidateCaches() {
        disabledStructureGlobs = null;
        disabledGeneratorGlobs = null;
        forcedGeneratorGlobs = null;
        disabledPredictionGlobs = null;
    }

    public static boolean isStructureDisabled(String id) {
        GlobList list = disabledStructureGlobs;
        if (list == null) {
            List<String> combined = new ArrayList<>();
            combined.addAll(Arrays.asList(general.disabledStructures));
            combined.addAll(Arrays.asList(worldGenerators.disabledGenerators));
            combined.addAll(compatDisabled);
            list = new GlobList(combined.toArray(new String[0]));
            disabledStructureGlobs = list;
        }
        return list.matches(id);
    }

    public static boolean isGeneratorDisabled(String id, String className) {
        GlobList list = disabledGeneratorGlobs;
        if (list == null) {
            List<String> combined = new ArrayList<>(Arrays.asList(worldGenerators.disabledGenerators));
            combined.addAll(compatDisabled);
            list = new GlobList(combined.toArray(new String[0]));
            disabledGeneratorGlobs = list;
        }
        return list.matches(id) || list.matches(className);
    }

    public static boolean isGeneratorForced(String id, String className) {
        GlobList list = forcedGeneratorGlobs;
        if (list == null) {
            list = new GlobList(worldGenerators.forcedGenerators);
            forcedGeneratorGlobs = list;
        }
        return list.matches(id) || list.matches(className);
    }

    public static boolean isPredictionDisabled(String id) {
        GlobList list = disabledPredictionGlobs;
        if (list == null) {
            list = new GlobList(compat.disabledPredictions);
            disabledPredictionGlobs = list;
        }
        return list.matches(id);
    }

    public static class General {
        public String[] disabledStructures = {"twilightforest:no_feature"};
    }

    public static class MapGen {
        public boolean enabled = true;
    }

    public static class WorldGenerators {
        public boolean enabled = true;
        public int minBlocks = 48;
        public double minDensity = 0.08;
        public int largeStructureBlocks = 2000;
        public String[] disabledGenerators = {};
        public String[] forcedGenerators = {"tconstruct:SlimeIslandGen"};
        public boolean logCandidates = false;
    }

    public static class Biomes {
        public int searchRadius = 6400;
        public int listRadius = 2048;
    }

    public static class Poi {
        public boolean enabled = true;
        public int searchRadius = 256;
        public boolean trackWorldGenChests = true;
    }

    public static class Compat {
        public boolean twilightForest = true;
        public boolean battleTowers = true;
        public boolean ruins = true;
        public boolean ancientWarfare = true;
        public boolean recurrentComplex = true;
        public boolean recurrentComplexDecorations = false;
        public boolean ae2Meteorites = true;
        public boolean galacticraft = true;
        public boolean villagePieces = true;
        public boolean predictStructures = true;
        public String[] disabledPredictions = {};
        public SearchByReliability searchByReliability = new SearchByReliability();
        public boolean playerChoice = true;
        public boolean choiceOperatorsOnly = false;
        public int confirmMaxSeconds = 20;
        public int confirmMaxCandidates = 64;
        public int confirmMillisPerTick = 20;
        public int predictionSearchRadius = 4096;
    }

    public static class SearchByReliability {
        public SearchMode exact = SearchMode.PREDICT;
        public SearchMode high = SearchMode.PREDICT;
        public SearchMode medium = SearchMode.PREDICT;
        public SearchMode low = SearchMode.GENERATED;
        public SearchMode veryLow = SearchMode.GENERATED;
        public SearchMode unknown = SearchMode.GENERATED;

        public SearchMode of(Reliability tier) {
            switch (tier) {
                case EXACT:
                    return exact;
                case HIGH:
                    return high;
                case MEDIUM:
                    return medium;
                case LOW:
                    return low;
                case VERY_LOW:
                    return veryLow;
                default:
                    return unknown;
            }
        }
    }

}
