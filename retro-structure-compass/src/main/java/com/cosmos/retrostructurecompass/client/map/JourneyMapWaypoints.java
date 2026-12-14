package com.cosmos.retrostructurecompass.client.map;

import com.cosmos.retrostructurecompass.Tags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;

import javax.annotation.Nullable;
import java.awt.Color;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Reflection-based JourneyMap 5.x (1.7.10) waypoint integration: adds temporary in-memory waypoints via
 * journeymap.client.model.Waypoint and WaypointStore.instance(), removing them when the target changes
 * or the compass leaves the player's inventory.
 */
final class JourneyMapWaypoints implements MapWaypoints.WaypointMap {

    private static final Color COLOR = new Color(0xFFAA00);
    private static final Color PREDICTED_COLOR = new Color(0xAAAAAA);

    private final Constructor<?> waypointCtor;
    private final Object typeNormal;
    @Nullable
    private final Method setOrigin;
    @Nullable
    private final Method setPersistent;
    private final Method storeInstance;
    private final Method storeAdd;
    private final Method storeRemove;
    @Nullable
    private final Method storeGet;
    @Nullable
    private final Method waypointGetId;

    private final Map<String, Object> shown = new HashMap<>();

    @SuppressWarnings({"unchecked", "rawtypes"})
    JourneyMapWaypoints() throws ReflectiveOperationException {
        Class<?> waypointClass = Class.forName("journeymap.client.model.Waypoint");
        Class<? extends Enum> typeClass = (Class<? extends Enum>) Class.forName("journeymap.client.model.Waypoint$Type");
        typeNormal = Enum.valueOf((Class) typeClass, "Normal");
        waypointCtor = waypointClass.getConstructor(String.class, int.class, int.class, int.class, Color.class, typeClass, int.class);
        setOrigin = optionalMethod(waypointClass, "setOrigin", String.class);
        setPersistent = optionalMethod(waypointClass, "setPersistent", boolean.class);
        waypointGetId = optionalMethod(waypointClass, "getId");

        Class<?> storeClass = Class.forName("journeymap.client.waypoint.WaypointStore");
        storeInstance = storeClass.getMethod("instance");
        storeAdd = storeClass.getMethod("add", waypointClass);
        storeRemove = storeClass.getMethod("remove", waypointClass);
        storeGet = optionalMethod(storeClass, "get", String.class);
    }

    @Nullable
    private static Method optionalMethod(Class<?> clazz, String name, Class<?>... params) {
        try {
            return clazz.getMethod(name, params);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    @Override
    public void show(Map<String, MapWaypoints.Mark> marks) {
        try {
            Object store = storeInstance.invoke(null);
            if (store == null) {
                return;
            }
            for (Iterator<Map.Entry<String, Object>> it = shown.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<String, Object> entry = it.next();
                if (!marks.containsKey(entry.getKey())) {
                    storeRemove.invoke(store, entry.getValue());
                    it.remove();
                }
            }
            for (Map.Entry<String, MapWaypoints.Mark> entry : marks.entrySet()) {
                Object existing = shown.get(entry.getKey());
                if (existing == null || !isStillInStore(store, existing)) {
                    Object wp = createWaypoint(entry.getValue());
                    storeAdd.invoke(store, wp);
                    shown.put(entry.getKey(), wp);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private boolean isStillInStore(Object store, Object waypoint) throws ReflectiveOperationException {
        if (storeGet == null || waypointGetId == null) {
            return true;
        }
        Object id = waypointGetId.invoke(waypoint);
        return id != null && storeGet.invoke(store, id) != null;
    }

    private Object createWaypoint(MapWaypoints.Mark mark) throws ReflectiveOperationException {
        EntityClientPlayerMP player = Minecraft.getMinecraft().thePlayer;
        int y = player != null ? (int) Math.floor(player.boundingBox.minY) : 64;
        Object wp = waypointCtor.newInstance(mark.name, mark.x, y, mark.z,
                mark.predicted ? PREDICTED_COLOR : COLOR, typeNormal, mark.dimension);
        if (setOrigin != null) {
            setOrigin.invoke(wp, Tags.MOD_ID);
        }
        if (setPersistent != null) {
            setPersistent.invoke(wp, false);
        }
        return wp;
    }

}
