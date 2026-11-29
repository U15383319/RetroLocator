package com.cosmos.retrostructurecompass;

import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Config(modid = Tags.MOD_ID)
public class RetroStructureCompassConfig {

    @Config.Comment("Client settings")
    public static final Client client = new Client();

    @Config.Comment("Visited / skipped structure history settings (server side)")
    public static final History history = new History();

    public enum HudSide {
        LEFT, RIGHT
    }

    public static class History {

        @Config.Comment({"Remember structures a player has arrived at or actively skipped (per player and dimension), so later searches",
                "can skip them and point to the next nearest instance instead."})
        public boolean enabled = true;

        @Config.Comment({"Horizontal distance (in blocks) within which approaching a compass's target automatically marks that structure",
                "as visited. Unconfirmed predictions are only marked once they confirm."})
        @Config.RangeInt(min = 16, max = 256)
        public int visitRadius = 64;

        @Config.Comment("Maximum remembered positions per structure per player per dimension (0 = unlimited; oldest entries are dropped first)")
        @Config.RangeInt(min = 0, max = 1000)
        public int maxEntriesPerStructure = 128;

        @Config.Comment({"When no more unsearched structures are found in range and the structure has recorded history: if true,",
                "automatically clear that structure's history and wrap around to the nearest one; if false, keep the history",
                "and tell the player how many were skipped so they can reset it in the GUI."})
        public boolean autoResetWhenExhausted = false;

    }

    public static class Client {

        @Config.Comment("Show the target structure, its coordinates and its distance while holding a compass, in a top corner (hudSide, hudLineOffset)")
        public boolean showHud = true;

        @Config.Comment("Which top corner they show in: LEFT or RIGHT")
        public HudSide hudSide = HudSide.LEFT;

        @Config.Comment("How many lines down from the top they start, e.g. to show below a minimap in the same corner")
        @Config.RangeInt(min = 0, max = 100)
        public int hudLineOffset = 0;

        @Config.Comment("Sort the structure list by mod instead of by name; the list's sort button changes and saves it")
        public boolean sortByMod = false;

        @Config.Comment({"Mark the target of each compass you carry as a waypoint on the map, with JourneyMap 5.x or Xaero's Minimap 26.2.0 or",
                "later installed. It isn't saved with your own waypoints, and goes once the compass has another target or isn't in your inventory"})
        public boolean mapWaypoints = true;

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
