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
