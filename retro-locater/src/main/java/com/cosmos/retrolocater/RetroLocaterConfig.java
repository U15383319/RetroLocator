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
    private static volatile GlobList disabledStructureGlobs;
    private static volatile GlobList disabledGeneratorGlobs;
    private static volatile GlobList forcedGeneratorGlobs;
    private static volatile GlobList disabledPredictionGlobs;

    private RetroLocaterConfig() {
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
                    new String[]{"twilightforest:no_feature"},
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
                            "twilightforest:TFGen*"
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

            compat.predictStructures = config.getBoolean("predictStructures", "compat", true,
                    "Predict where structures generate from seed/biomes where supported.");
            compat.disabledPredictions = config.getStringList("disabledPredictions", "compat",
                    new String[0],
                    "Predicted structures to leave out by id; '*' is a wildcard.");
            compat.playerChoice = config.getBoolean("playerChoice", "compat", true,
                    "Whether players may choose search mode (default|predict|confirm|generated) in /locate structure.");
            compat.choiceOperatorsOnly = config.getBoolean("choiceOperatorsOnly", "compat", false,
                    "With playerChoice, only operators (permission level 2) may choose search mode.");
            compat.predictionSearchRadius = config.getInt("predictionSearchRadius", "compat", 4096, 256, 32000,
                    "How far replayed/predicted structures are searched for, in blocks.");

            compat.searchByReliability.exact = parseMode(config.getString("exact", "compat.searchByReliability", "PREDICT",
                    "Search mode for exact structures: PREDICT or GENERATED."), SearchMode.PREDICT);
            compat.searchByReliability.high = parseMode(config.getString("high", "compat.searchByReliability", "PREDICT",
                    "Search mode for high-reliability predictions: PREDICT, CONFIRM or GENERATED."), SearchMode.PREDICT);
            compat.searchByReliability.medium = parseMode(config.getString("medium", "compat.searchByReliability", "PREDICT",
                    "Search mode for medium-reliability predictions: PREDICT, CONFIRM or GENERATED."), SearchMode.PREDICT);
            compat.searchByReliability.low = parseMode(config.getString("low", "compat.searchByReliability", "GENERATED",
                    "Search mode for low-reliability predictions: PREDICT, CONFIRM or GENERATED."), SearchMode.GENERATED);
            compat.searchByReliability.veryLow = parseMode(config.getString("very_low", "compat.searchByReliability", "GENERATED",
                    "Search mode for very_low-reliability predictions: PREDICT, CONFIRM or GENERATED."), SearchMode.GENERATED);
            compat.searchByReliability.unknown = parseMode(config.getString("unknown", "compat.searchByReliability", "GENERATED",
                    "Search mode for unknown-reliability predictions: PREDICT, CONFIRM or GENERATED."), SearchMode.GENERATED);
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
            list = new GlobList(combined.toArray(new String[0]));
            disabledStructureGlobs = list;
        }
        return list.matches(id);
    }

    public static boolean isGeneratorDisabled(String id, String className) {
        GlobList list = disabledGeneratorGlobs;
        if (list == null) {
            list = new GlobList(worldGenerators.disabledGenerators);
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
        public boolean predictStructures = true;
        public String[] disabledPredictions = {};
        public SearchByReliability searchByReliability = new SearchByReliability();
        public boolean playerChoice = true;
        public boolean choiceOperatorsOnly = false;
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
