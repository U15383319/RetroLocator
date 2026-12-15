package com.cosmos.retrostructurecompass;

import net.minecraftforge.common.config.Configuration;

import java.io.File;
import java.util.Locale;

public final class RetroStructureCompassConfig {

    public static final Client client = new Client();
    public static final History history = new History();

    private static Configuration config;

    private RetroStructureCompassConfig() {
    }

    public enum HudSide {
        LEFT, RIGHT
    }

    public static final class History {
        public boolean enabled = true;
        public int visitRadius = 64;
        public int maxEntriesPerStructure = 128;
        public boolean autoResetWhenExhausted = false;
    }

    public static final class Client {
        public boolean showHud = true;
        public HudSide hudSide = HudSide.LEFT;
        public int hudLineOffset = 0;
        public boolean sortByMod = false;
        public boolean mapWaypoints = true;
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
        history.enabled = config.getBoolean("enabled", "history", true,
                "Remember structures a player has arrived at or actively skipped (per player and dimension), so later searches can skip them.");
        history.visitRadius = config.getInt("visitRadius", "history", 64, 16, 256,
                "Horizontal distance (in blocks) within which approaching a compass's target automatically marks that structure as visited.");
        history.maxEntriesPerStructure = config.getInt("maxEntriesPerStructure", "history", 128, 0, 1000,
                "Maximum remembered positions per structure per player per dimension (0 = unlimited; oldest entries are dropped first).");
        history.autoResetWhenExhausted = config.getBoolean("autoResetWhenExhausted", "history", false,
                "When no more unsearched structures are found in range, automatically clear that structure's history and wrap around to the nearest one.");

        client.showHud = config.getBoolean("showHud", "client", true,
                "Show the target structure, its coordinates and its distance while holding a compass, in a top corner.");
        String side = config.getString("hudSide", "client", "LEFT",
                "Which top corner they show in: LEFT or RIGHT", new String[]{"LEFT", "RIGHT"});
        client.hudSide = "RIGHT".equalsIgnoreCase(side.trim()) ? HudSide.RIGHT : HudSide.LEFT;
        client.hudLineOffset = config.getInt("hudLineOffset", "client", 0, 0, 100,
                "How many lines down from the top they start, e.g. to show below a minimap in the same corner.");
        client.sortByMod = config.getBoolean("sortByMod", "client", false,
                "Sort the structure list by mod instead of by name; the list's sort button changes and saves it.");
        client.mapWaypoints = config.getBoolean("mapWaypoints", "client", true,
                "Mark the target of each compass you carry as a temporary waypoint on JourneyMap 5.x (1.7.10) when installed.");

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

    public static String hudSideName() {
        return client.hudSide.name().toUpperCase(Locale.ROOT);
    }

}
