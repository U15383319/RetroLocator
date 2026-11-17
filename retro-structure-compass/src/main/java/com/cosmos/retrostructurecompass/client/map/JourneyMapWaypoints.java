package com.cosmos.retrostructurecompass.client.map;

import com.cosmos.retrostructurecompass.RetroStructureCompass;
import com.cosmos.retrostructurecompass.Tags;
import journeymap.client.api.IClientAPI;
import journeymap.client.api.display.DisplayType;
import journeymap.client.api.display.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Compass targets as JourneyMap waypoints: not saved with the player's own, not editable, and gone once the compass
 * has another target or isn't carried any more.
 */
final class JourneyMapWaypoints implements MapWaypoints.WaypointMap {

    private static final int COLOR = 0xFFAA00;
    private static final int PREDICTED_COLOR = 0xAAAAAA;

    private final IClientAPI api;
    private final Map<String, Waypoint> shown = new HashMap<>();
    private boolean warned;

    JourneyMapWaypoints(IClientAPI api) {
        this.api = api;
    }

    @Override
    public void show(Map<String, MapWaypoints.Mark> marks) {
        // The player can turn off waypoints from other mods in JourneyMap's options
        boolean accepted = api.playerAccepts(Tags.MOD_ID, DisplayType.Waypoint);
        for (Iterator<Map.Entry<String, Waypoint>> it = shown.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Waypoint> entry = it.next();
            if (!accepted || !marks.containsKey(entry.getKey())) {
                api.remove(entry.getValue());
                it.remove();
            }
        }
        if (!accepted) {
            return;
        }
        for (Map.Entry<String, MapWaypoints.Mark> entry : marks.entrySet()) {
            Waypoint waypoint = shown.get(entry.getKey());
            // JourneyMap drops other mods' waypoints when the player changes worlds
            if (waypoint == null || !api.exists(waypoint)) {
                show(entry.getKey(), entry.getValue());
            }
        }
    }

    private void show(String id, MapWaypoints.Mark mark) {
        // Only x and z are known; the waypoint sits at the player's height when it's made
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        int y = player != null ? (int) Math.floor(player.posY) : 64;
        Waypoint waypoint = new Waypoint(Tags.MOD_ID, id, mark.name, mark.dimension, new BlockPos(mark.x, y, mark.z));
        waypoint.setPersistent(false);
        waypoint.setEditable(false);
        waypoint.setColor(mark.predicted ? PREDICTED_COLOR : COLOR);
        try {
            api.show(waypoint);
            shown.put(id, waypoint);
        } catch (Exception e) {
            if (!warned) {
                warned = true;
                RetroStructureCompass.LOGGER.warn("JourneyMap didn't take the waypoint for {}", mark.name, e);
            }
        }
    }

}
