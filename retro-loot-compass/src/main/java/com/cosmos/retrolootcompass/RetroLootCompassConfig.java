package com.cosmos.retrolootcompass;

import net.minecraftforge.common.config.Configuration;

import java.io.File;

public final class RetroLootCompassConfig {

    public static int searchRadius = 256;
    public static int searchHeight = 256;
    public static int searchIntervalTicks = 20;
    public static int highlightSeconds = 5;
    public static boolean enableRecipe = true;

    private static Configuration config;

    private RetroLootCompassConfig() {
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
        searchRadius = config.getInt("searchRadius", Configuration.CATEGORY_GENERAL, 256, 4, 1024,
                "How far the compass looks, in blocks of horizontal distance. Set on the server.");
        searchHeight = config.getInt("searchHeight", Configuration.CATEGORY_GENERAL, 256, 2, 256,
                "How far the compass looks up and down, in blocks. Set on the server.");
        searchIntervalTicks = config.getInt("searchIntervalTicks", Configuration.CATEGORY_GENERAL, 20, 5, 200,
                "How often the compass looks again, in ticks (20 ticks = 1 second). Set on the server.");
        highlightSeconds = config.getInt("highlightSeconds", Configuration.CATEGORY_GENERAL, 5, 0, 60,
                "Right-clicking the compass outlines its target through walls; how long, in seconds. 0 turns it off.");
        enableRecipe = config.getBoolean("enableRecipe", Configuration.CATEGORY_GENERAL, true,
                "Whether the compass can be crafted (gold, an ender chest, a compass and a diamond). Requires restart.");
        if (config.hasChanged()) {
            config.save();
        }
    }

}
