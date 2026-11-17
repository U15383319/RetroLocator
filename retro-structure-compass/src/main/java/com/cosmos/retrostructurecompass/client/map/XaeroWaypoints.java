package com.cosmos.retrostructurecompass.client.map;

import com.cosmos.retrostructurecompass.Tags;
import net.minecraft.util.ResourceLocation;
import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.module.MinimapSession;
import xaero.hud.minimap.waypoint.WaypointColor;
import xaero.hud.minimap.waypoint.WaypointPurpose;
import xaero.hud.minimap.waypoint.thirdparty.ThirdPartyWaypointManager;
import xaero.hud.minimap.waypoint.thirdparty.ThirdPartyWaypoints;
import xaero.hud.minimap.world.container.MinimapWorldContainer;
import xaero.hud.minimap.world.container.MinimapWorldRootContainer;

import java.util.Map;

/**
 * Compass targets as Xaero's Minimap waypoints, through its waypoints from other mods (the way it shows Waystones):
 * kept apart from the player's own, never saved, also on Xaero's World Map. Only loaded where the minimap is
 * installed; in a version without these classes the first update fails with a LinkageError, and MapWaypoints
 * leaves it out.
 */
final class XaeroWaypoints implements MapWaypoints.WaypointMap {

    private static final ResourceLocation ORIGIN = new ResourceLocation(Tags.MOD_ID, "compass");

    private MinimapSession session;
    private String shown = "";

    @Override
    public void show(Map<String, MapWaypoints.Mark> marks) {
        MinimapSession current = BuiltInHudModules.MINIMAP.getCurrentSession();
        if (current == null) {
            session = null;
            return;
        }
        StringBuilder signature = new StringBuilder();
        for (Map.Entry<String, MapWaypoints.Mark> entry : marks.entrySet()) {
            signature.append(entry.getKey()).append('=').append(entry.getValue().name).append('\n');
        }
        // A new session (another world or server) starts without them
        if (current == session && signature.toString().equals(shown)) {
            return;
        }
        MinimapWorldRootContainer root = current.getWorldManager().getAutoRootContainer();
        for (MinimapWorldContainer container : root.getSubContainers()) {
            ThirdPartyWaypointManager manager = container.getThirdPartyWaypointManager();
            for (ThirdPartyWaypoints waypoints : manager.getAll()) {
                if (ORIGIN.equals(waypoints.getOriginId())) {
                    waypoints.clear();
                }
            }
        }
        for (Map.Entry<String, MapWaypoints.Mark> entry : marks.entrySet()) {
            MapWaypoints.Mark mark = entry.getValue();
            String dimension = current.getDimensionHelper().getDimensionDirectoryName(mark.dimension);
            MinimapWorldContainer container = root.addSubContainer(root.getPath().resolve(dimension));
            // Only x and z are known: the waypoint has no height, like one set from the map
            Waypoint waypoint = new Waypoint(mark.x, 64, mark.z, mark.name, initials(mark.name),
                    mark.predicted ? WaypointColor.GRAY : WaypointColor.GOLD, WaypointPurpose.NORMAL, false, false);
            container.getThirdPartyWaypointManager().get(ORIGIN).add(entry.getKey(), waypoint);
        }
        session = current;
        shown = signature.toString();
    }

    private static String initials(String name) {
        return name.isEmpty() ? "?" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase();
    }

}
