package com.cosmos.retrolootcompass;

import net.minecraftforge.common.config.Config;

@Config(modid = Tags.MOD_ID)
public class RetroLootCompassConfig {

    @Config.Comment({"How far the compass looks, in blocks of horizontal distance, like /locate poi (256). Only loaded areas are",
            "searched, so what lies beyond the loaded area around players is never found. Set on the server."})
    @Config.RangeInt(min = 4, max = 1024)
    public static int searchRadius = 256;

    @Config.Comment("How far the compass looks up and down, in blocks; 256 (the default) is any height, like /locate poi. Set on the server.")
    @Config.RangeInt(min = 2, max = 256)
    public static int searchHeight = 256;

    @Config.Comment("How often the compass looks again, in ticks (20 ticks = 1 second). Set on the server.")
    @Config.RangeInt(min = 5, max = 200)
    public static int searchIntervalTicks = 20;

    @Config.Comment("Right-clicking the compass outlines its target through walls; how long, in seconds. 0 turns it off.")
    @Config.RangeInt(min = 0, max = 60)
    public static int highlightSeconds = 5;

    @Config.Comment({"Whether the compass can be crafted (gold, an ender chest, a compass and a diamond). Turn it off to hand the compass out",
            "another way, e.g. as a quest reward."})
    @Config.RequiresMcRestart
    public static boolean enableRecipe = true;

}
