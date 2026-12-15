package com.cosmos.retrobiomecompass;

import net.minecraftforge.common.config.Configuration;

import java.io.File;
import java.util.Locale;

public final class RetroBiomeCompassConfig {

    public static String[] biomeBlacklist = {};
    public static final Client client = new Client();
    public static final History history = new History();

    private static Configuration config;

    private RetroBiomeCompassConfig() {
    }

    public enum HudSide {
        LEFT, RIGHT
    }

    public static final class History {
        public boolean enabled = true;
        public int visitRadius = 64;
        public int minSpacing = 256;
        public int maxRegionRadius = 2048;
        public int maxEntriesPerBiome = 64;
        public boolean autoResetWhenExhausted = false;
    }

    public static final class Client {
        public boolean showHud = true;
        public HudSide hudSide = HudSide.LEFT;
        public int hudLineOffset = 0;
        public boolean sortByMod = false;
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
        biomeBlacklist = config.getStringList("biomeBlacklist", Configuration.CATEGORY_GENERAL, new String[0],
                "Biomes the compass doesn't list or search for, by virtual id, e.g. \"minecraft:ocean\".");

        history.enabled = config.getBoolean("enabled", "history", true,
                "Remember biomes each player has arrived at or actively skipped per dimension, so the compass can locate the next biome patch.");
        history.visitRadius = config.getInt("visitRadius", "history", 64, 8, 512,
                "Horizontal distance in blocks within which entering the target biome automatically marks it visited.");
        history.minSpacing = config.getInt("minSpacing", "history", 256, 0, 4096,
                "Minimum horizontal distance in blocks skipped around each visited biome spot, in addition to skipping its connected region.");
        history.maxRegionRadius = config.getInt("maxRegionRadius", "history", 2048, 64, 8192,
                "Maximum radius in blocks for flood-filling the connected patch of a visited biome.");
        history.maxEntriesPerBiome = config.getInt("maxEntriesPerBiome", "history", 64, 1, 512,
                "Maximum number of visited spots remembered per player, dimension and biome; oldest entries are dropped first.");
        history.autoResetWhenExhausted = config.getBoolean("autoResetWhenExhausted", "history", false,
                "When no more unvisited patches of a biome are found within search range, automatically clear its history and wrap around.");

        client.showHud = config.getBoolean("showHud", "client", true,
                "Show the target biome, its coordinates and its distance while holding a compass, in a top corner.");
        String side = config.getString("hudSide", "client", "LEFT",
                "Which top corner they show in: LEFT or RIGHT", new String[]{"LEFT", "RIGHT"});
        client.hudSide = "RIGHT".equalsIgnoreCase(side.trim()) ? HudSide.RIGHT : HudSide.LEFT;
        client.hudLineOffset = config.getInt("hudLineOffset", "client", 0, 0, 100,
                "How many lines down from the top they start, e.g. to show below a minimap in the same corner.");
        client.sortByMod = config.getBoolean("sortByMod", "client", false,
                "Sort the biome list by mod instead of by name; the list's sort button changes and saves it.");

        if (config.hasChanged()) {
            config.save();
        }
    }

    public static void saveSortByMod(boolean value) {
        client.sortByMod = value;
        if (config != null) {
            config.get("client", "sortByMod", false).set(value);
            config.save();
        }
    }

    public static boolean isBlacklisted(String id) {
        String lower = id.toLowerCase(Locale.ROOT);
        for (String entry : biomeBlacklist) {
            if (entry.trim().toLowerCase(Locale.ROOT).equals(lower)) {
                return true;
            }
        }
        return false;
    }

}
