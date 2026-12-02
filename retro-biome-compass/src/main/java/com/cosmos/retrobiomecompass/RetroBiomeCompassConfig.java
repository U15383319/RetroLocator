package com.cosmos.retrobiomecompass;

import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Locale;

@Config(modid = Tags.MOD_ID)
public class RetroBiomeCompassConfig {

    @Config.Comment({"Biomes the compass doesn't list or search for, by registry name, e.g. \"minecraft:ocean\". Set on the server. How far",
            "the compass searches is Retro Locator Almanac's biomes.searchRadius, the same as /locate biome."})
    public static String[] biomeBlacklist = {};

    @Config.Comment("Client settings")
    public static final Client client = new Client();

    @Config.Comment("Visited biome history and \"next biome\" settings. Set on the server.")
    public static final History history = new History();

    public static class History {

        @Config.Comment({"Remember biomes each player has arrived at or actively skipped (shift-right-click or locating the current target",
                "again) per dimension, so the compass can locate the next biome patch."})
        public boolean enabled = true;

        @Config.Comment("Horizontal distance in blocks within which entering the target biome automatically marks it visited")
        @Config.RangeInt(min = 8, max = 512)
        public int visitRadius = 64;

        @Config.Comment({"Minimum horizontal distance in blocks skipped around each visited biome spot, in addition to skipping its connected",
                "region (prevents thin dividers like rivers from immediately re-matching the same area)."})
        @Config.RangeInt(min = 0, max = 4096)
        public int minSpacing = 256;

        @Config.Comment({"Maximum radius in blocks for flood-filling the connected patch of a visited biome, so vast biomes such as oceans",
                "are bounded instead of skipping the entire map."})
        @Config.RangeInt(min = 64, max = 8192)
        public int maxRegionRadius = 2048;

        @Config.Comment("Maximum number of visited spots remembered per player, dimension and biome; oldest entries are dropped first")
        @Config.RangeInt(min = 1, max = 512)
        public int maxEntriesPerBiome = 64;

        @Config.Comment({"When no more unvisited patches of a biome are found within search range, automatically clear its history and wrap",
                "around to the nearest one instead of reporting none left."})
        public boolean autoResetWhenExhausted = false;

    }

    public enum HudSide {
        LEFT, RIGHT
    }

    public static class Client {

        @Config.Comment("Show the target biome, its coordinates and its distance while holding a compass, in a top corner (hudSide, hudLineOffset)")
        public boolean showHud = true;

        @Config.Comment("Which top corner they show in: LEFT or RIGHT")
        public HudSide hudSide = HudSide.LEFT;

        @Config.Comment("How many lines down from the top they start, e.g. to show below a minimap in the same corner")
        @Config.RangeInt(min = 0, max = 100)
        public int hudLineOffset = 0;

        @Config.Comment("Sort the biome list by mod instead of by name; the list's sort button changes and saves it")
        public boolean sortByMod = false;

    }

    public static boolean isBlacklisted(String id) {
        for (String entry : biomeBlacklist) {
            if (entry.trim().toLowerCase(Locale.ROOT).equals(id.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    @Mod.EventBusSubscriber(modid = Tags.MOD_ID)
    public static final class Sync {

        private Sync() {
        }

        @SubscribeEvent
        public static void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
            if (Tags.MOD_ID.equals(event.getModID())) {
                ConfigManager.sync(Tags.MOD_ID, Config.Type.INSTANCE);
            }
        }

    }

}
