package com.cosmos.retrostructurecompass.client.map;

import com.cosmos.retrostructurecompass.RetroStructureCompass;
import com.cosmos.retrostructurecompass.RetroStructureCompassConfig;
import com.cosmos.retrostructurecompass.Tags;
import com.cosmos.retrostructurecompass.client.ClientStructureNames;
import com.cosmos.retrostructurecompass.item.CompassTarget;
import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Marks the targets of the compasses in the player's inventory on the map mods installed, as waypoints that last
 * while the compass has that target and is carried. Each map mod adds itself with {@link #addMap} when it loads.
 */
public final class MapWaypoints {

    private static final int INTERVAL_TICKS = 10;
    private static final List<WaypointMap> MAPS = new CopyOnWriteArrayList<>();

    private int ticks;
    private boolean shown;

    /**
     * A map mod's side: show exactly these marks, replacing the ones shown before
     */
    public interface WaypointMap {

        void show(Map<String, Mark> marks);

    }

    /**
     * A compass target to show: the id stays the same while the target does
     */
    public static final class Mark {

        public final String name;
        public final int dimension;
        public final int x;
        public final int z;
        public final boolean predicted;

        Mark(String name, int dimension, int x, int z, boolean predicted) {
            this.name = name;
            this.dimension = dimension;
            this.x = x;
            this.z = z;
            this.predicted = predicted;
        }

    }

    public static void addMap(WaypointMap map) {
        MAPS.add(map);
    }

    /**
     * The maps that aren't found by their own plugin system: Xaero's Minimap
     */
    public static void addInstalledMaps() {
        if (Loader.isModLoaded("xaerominimap") || Loader.isModLoaded("xaerominimapfair")) {
            try {
                addMap(new XaeroWaypoints());
            } catch (LinkageError e) {
                RetroStructureCompass.LOGGER.warn("This version of Xaero's Minimap takes no waypoints from other mods, leaving it out", e);
            }
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || MAPS.isEmpty() || ++ticks < INTERVAL_TICKS) {
            return;
        }
        ticks = 0;
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        Map<String, Mark> marks = player != null && RetroStructureCompassConfig.client.mapWaypoints ? marks(player) : Collections.emptyMap();
        if (marks.isEmpty() && !shown) {
            return;
        }
        shown = !marks.isEmpty();
        for (WaypointMap map : MAPS) {
            try {
                map.show(marks);
            } catch (RuntimeException | LinkageError e) {
                // A version of the map mod that works differently: leave it alone from now on
                MAPS.remove(map);
                RetroStructureCompass.LOGGER.warn("Couldn't show compass targets on a map, leaving it out", e);
            }
        }
    }

    private static Map<String, Mark> marks(EntityPlayerSP player) {
        Map<String, Mark> marks = new LinkedHashMap<>();
        addMarks(marks, player.inventory.mainInventory);
        addMarks(marks, player.inventory.offHandInventory);
        return marks;
    }

    private static void addMarks(Map<String, Mark> marks, List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            CompassTarget target = stack.getItem() instanceof ItemStructureCompass ? CompassTarget.read(stack) : null;
            BlockPos position = target != null && !target.isConfirming() ? target.getPosition() : null;
            if (position == null) {
                continue;
            }
            // An exact position is there for sure, it only hasn't generated
            boolean predicted = target.isPredicted() && !target.isExactUnexplored();
            String name = ClientStructureNames.displayName(target.getStructure());
            if (predicted) {
                name = I18n.format(Tags.MOD_ID + ".waypoint.predicted", name);
            }
            String id = target.getStructure() + "@" + target.getDimension() + ":" + position.getX() + "," + position.getZ() + (predicted ? "?" : "");
            marks.put(id, new Mark(name, target.getDimension(), position.getX(), position.getZ(), predicted));
        }
    }

}
