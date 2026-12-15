package com.cosmos.retrostructurecompass.client.map;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrostructurecompass.RetroStructureCompass;
import com.cosmos.retrostructurecompass.RetroStructureCompassConfig;
import com.cosmos.retrostructurecompass.Tags;
import com.cosmos.retrostructurecompass.client.ClientStructureNames;
import com.cosmos.retrostructurecompass.item.CompassTarget;
import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Marks the targets of Structure Compasses in the player's inventory on installed map mods (e.g. JourneyMap 5.x)
 * as temporary waypoints that disappear when the target changes or the compass leaves the inventory.
 */
public final class MapWaypoints {

    private static final int INTERVAL_TICKS = 10;
    private static final List<WaypointMap> MAPS = new CopyOnWriteArrayList<>();

    private int ticks;
    private boolean shown;

    public interface WaypointMap {
        void show(Map<String, Mark> marks);
    }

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

    public static void addInstalledMaps() {
        if (Loader.isModLoaded("journeymap")) {
            try {
                addMap(new JourneyMapWaypoints());
                RetroStructureCompass.LOGGER.info("JourneyMap waypoint integration enabled for Structure Compass");
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                RetroStructureCompass.LOGGER.debug("JourneyMap 5.x/6.x waypoint integration skipped", e);
            }
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || MAPS.isEmpty() || ++ticks < INTERVAL_TICKS) {
            return;
        }
        ticks = 0;
        EntityClientPlayerMP player = Minecraft.getMinecraft().thePlayer;
        Map<String, Mark> marks = player != null && RetroStructureCompassConfig.client.mapWaypoints ? marks(player) : Collections.emptyMap();
        if (marks.isEmpty() && !shown) {
            return;
        }
        shown = !marks.isEmpty();
        for (WaypointMap map : MAPS) {
            try {
                map.show(marks);
            } catch (RuntimeException | LinkageError e) {
                MAPS.remove(map);
                RetroStructureCompass.LOGGER.warn("Couldn't show compass targets on a map, leaving it out", e);
            }
        }
    }

    private static Map<String, Mark> marks(EntityClientPlayerMP player) {
        Map<String, Mark> marks = new LinkedHashMap<>();
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack == null || !(stack.getItem() instanceof ItemStructureCompass)) {
                continue;
            }
            CompassTarget target = CompassTarget.read(stack);
            BlockPos position = target != null && !target.isConfirming() ? target.getPosition() : null;
            if (position == null) {
                continue;
            }
            boolean predicted = target.isPredicted() && !target.isExactUnexplored();
            String name = ClientStructureNames.displayName(target.getStructure());
            if (predicted) {
                name = I18n.format(Tags.MOD_ID + ".waypoint.predicted", name);
            }
            String id = target.getStructure() + "@" + target.getDimension() + ":" + position.getX() + "," + position.getZ() + (predicted ? "?" : "");
            marks.put(id, new Mark(name, target.getDimension(), position.getX(), position.getZ(), predicted));
        }
        return marks;
    }

}
