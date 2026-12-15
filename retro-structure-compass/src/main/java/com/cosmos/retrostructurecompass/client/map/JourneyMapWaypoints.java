package com.cosmos.retrostructurecompass.client.map;

import com.cosmos.retrostructurecompass.Tags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;

import javax.annotation.Nullable;
import java.awt.Color;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Reflection-based JourneyMap (1.7.10) waypoint integration supporting both:
 * - JourneyMap 5.x (5.1.x / 5.2.x): journeymap.client.model.Waypoint + journeymap.client.waypoint.WaypointStore
 * - JourneyMap 6.x (6.0.x): journeymap.api.v2.common.waypoint.WaypointFactory + journeymap.common.waypoint.WaypointStore
 * Adds temporary non-persistent waypoints that are removed when the compass target changes or leaves the inventory.
 */
final class JourneyMapWaypoints implements MapWaypoints.WaypointMap {

    private static final int COLOR_RGB = 0xFFAA00;
    private static final int PREDICTED_COLOR_RGB = 0xAAAAAA;
    private static final Color COLOR = new Color(COLOR_RGB);
    private static final Color PREDICTED_COLOR = new Color(PREDICTED_COLOR_RGB);

    private final Backend backend;
    private final Map<String, Object> shown = new HashMap<>();

    JourneyMapWaypoints() throws ReflectiveOperationException {
        Backend resolved;
        try {
            resolved = new V5Backend();
        } catch (ReflectiveOperationException | LinkageError v5Err) {
            try {
                resolved = new V6Backend();
            } catch (ReflectiveOperationException | LinkageError v6Err) {
                v6Err.addSuppressed(v5Err);
                if (v6Err instanceof ReflectiveOperationException) {
                    throw (ReflectiveOperationException) v6Err;
                }
                throw new ReflectiveOperationException("No compatible JourneyMap 5.x or 6.x waypoint API found", v6Err);
            }
        }
        this.backend = resolved;
    }

    @Override
    public void show(Map<String, MapWaypoints.Mark> marks) {
        try {
            Object store = backend.store();
            if (store == null) {
                return;
            }
            for (Iterator<Map.Entry<String, Object>> it = shown.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<String, Object> entry = it.next();
                if (!marks.containsKey(entry.getKey())) {
                    backend.remove(store, entry.getValue());
                    it.remove();
                }
            }
            for (Map.Entry<String, MapWaypoints.Mark> entry : marks.entrySet()) {
                Object existing = shown.get(entry.getKey());
                if (existing == null || !backend.exists(store, existing)) {
                    Object wp = backend.create(entry.getValue(), playerY());
                    backend.add(store, wp);
                    shown.put(entry.getKey(), wp);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static int playerY() {
        EntityClientPlayerMP player = Minecraft.getMinecraft().thePlayer;
        return player != null ? (int) Math.floor(player.boundingBox.minY) : 64;
    }

    @Nullable
    private static Method optionalMethod(Class<?> clazz, String name, Class<?>... params) {
        try {
            return clazz.getMethod(name, params);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private interface Backend {
        @Nullable
        Object store() throws ReflectiveOperationException;

        Object create(MapWaypoints.Mark mark, int y) throws ReflectiveOperationException;

        void add(Object store, Object waypoint) throws ReflectiveOperationException;

        void remove(Object store, Object waypoint) throws ReflectiveOperationException;

        boolean exists(Object store, Object waypoint) throws ReflectiveOperationException;
    }

    private static final class V5Backend implements Backend {
        private final Constructor<?> waypointCtor;
        private final Object typeNormal;
        @Nullable
        private final Method setOrigin;
        @Nullable
        private final Object originValue;
        @Nullable
        private final Method setPersistent;
        @Nullable
        private final Method setDirty;
        private final Method storeInstance;
        private final Method storeAdd;
        private final Method storeRemove;
        @Nullable
        private final Method storeGet;
        @Nullable
        private final Method storeGetAll;
        @Nullable
        private final Method waypointGetId;

        @SuppressWarnings({"unchecked", "rawtypes"})
        V5Backend() throws ReflectiveOperationException {
            Class<?> waypointClass = Class.forName("journeymap.client.model.Waypoint");
            Class<? extends Enum> typeClass = (Class<? extends Enum>) Class.forName("journeymap.client.model.Waypoint$Type");
            typeNormal = Enum.valueOf((Class) typeClass, "Normal");
            // JourneyMap 5.1.x / 5.2.x (GTNH) takes boxed Integer for dimension; fall back to primitive int if needed
            Constructor<?> ctor;
            try {
                ctor = waypointClass.getConstructor(String.class, int.class, int.class, int.class, Color.class, typeClass, Integer.class);
            } catch (NoSuchMethodException e) {
                ctor = waypointClass.getConstructor(String.class, int.class, int.class, int.class, Color.class, typeClass, int.class);
            }
            waypointCtor = ctor;
            Method originMethod = optionalMethod(waypointClass, "setOrigin", String.class);
            Object originVal = originMethod != null ? Tags.MOD_ID : null;
            if (originMethod == null) {
                try {
                    Class<? extends Enum> originEnum = (Class<? extends Enum>) Class.forName("journeymap.client.model.Waypoint$Origin");
                    originMethod = optionalMethod(waypointClass, "setOrigin", originEnum);
                    if (originMethod != null) {
                        for (String name : new String[]{"External", "TEMP", "Temp"}) {
                            try {
                                originVal = Enum.valueOf((Class) originEnum, name);
                                break;
                            } catch (IllegalArgumentException ignored) {
                            }
                        }
                        if (originVal == null) {
                            originMethod = null;
                        }
                    }
                } catch (ClassNotFoundException ignored) {
                }
            }
            setOrigin = originMethod;
            originValue = originVal;
            setPersistent = optionalMethod(waypointClass, "setPersistent", boolean.class);
            setDirty = optionalMethod(waypointClass, "setDirty", boolean.class);
            waypointGetId = optionalMethod(waypointClass, "getId");

            Class<?> storeClass = Class.forName("journeymap.client.waypoint.WaypointStore");
            storeInstance = storeClass.getMethod("instance");
            storeAdd = storeClass.getMethod("add", waypointClass);
            storeRemove = storeClass.getMethod("remove", waypointClass);
            storeGet = optionalMethod(storeClass, "get", String.class);
            storeGetAll = optionalMethod(storeClass, "getAll");
        }

        @Nullable
        @Override
        public Object store() throws ReflectiveOperationException {
            return storeInstance.invoke(null);
        }

        @Override
        public Object create(MapWaypoints.Mark mark, int y) throws ReflectiveOperationException {
            Object wp = waypointCtor.newInstance(mark.name, mark.x, y, mark.z,
                    mark.predicted ? PREDICTED_COLOR : COLOR, typeNormal, Integer.valueOf(mark.dimension));
            if (setOrigin != null && originValue != null) {
                setOrigin.invoke(wp, originValue);
            }
            if (setPersistent != null) {
                setPersistent.invoke(wp, false);
            }
            if (setDirty != null) {
                setDirty.invoke(wp, false);
            }
            return wp;
        }

        @Override
        public void add(Object store, Object waypoint) throws ReflectiveOperationException {
            storeAdd.invoke(store, waypoint);
        }

        @Override
        public void remove(Object store, Object waypoint) throws ReflectiveOperationException {
            storeRemove.invoke(store, waypoint);
        }

        @Override
        public boolean exists(Object store, Object waypoint) throws ReflectiveOperationException {
            if (waypointGetId == null) {
                return true;
            }
            Object id = waypointGetId.invoke(waypoint);
            if (id == null) {
                return false;
            }
            if (storeGet != null) {
                return storeGet.invoke(store, id) != null;
            }
            if (storeGetAll != null) {
                Object all = storeGetAll.invoke(store);
                if (all instanceof Collection) {
                    for (Object existing : (Collection<?>) all) {
                        if (id.equals(waypointGetId.invoke(existing))) {
                            return true;
                        }
                    }
                    return false;
                }
            }
            return true;
        }
    }

    private static final class V6Backend implements Backend {
        private final Constructor<?> blockPosCtor;
        private final Method createWaypoint;
        @Nullable
        private final Method setColor;
        @Nullable
        private final Method setPersistent;
        @Nullable
        private final Method getId;
        private final Method storeGetInstance;
        private final Method storeSave;
        private final Method storeRemove;
        @Nullable
        private final Method storeGet;
        private final Method scopeSelf;

        V6Backend() throws ReflectiveOperationException {
            Class<?> blockPosClass = Class.forName("journeymap.api.v2.common.util.BlockPos");
            blockPosCtor = blockPosClass.getConstructor(int.class, int.class, int.class);
            Class<?> factoryClass = Class.forName("journeymap.api.v2.common.waypoint.WaypointFactory");
            createWaypoint = factoryClass.getMethod("createWaypoint", String.class, blockPosClass, String.class, int.class, boolean.class);
            Class<?> waypointInterface = Class.forName("journeymap.api.v2.common.waypoint.Waypoint");
            setColor = optionalMethod(waypointInterface, "setColor", int.class);
            setPersistent = optionalMethod(waypointInterface, "setPersistent", boolean.class);
            Method idMethod = optionalMethod(waypointInterface, "getId");
            getId = idMethod != null ? idMethod : optionalMethod(waypointInterface, "getGuid");

            Class<?> clientWpClass = Class.forName("journeymap.client.waypoint.ClientWaypointImpl");
            Class<?> scopeClass = Class.forName("journeymap.common.waypoint.WaypointScope");
            scopeSelf = scopeClass.getMethod("self");
            Class<?> storeClass = Class.forName("journeymap.common.waypoint.WaypointStore");
            storeGetInstance = storeClass.getMethod("getInstance");
            storeSave = storeClass.getMethod("save", clientWpClass, boolean.class, scopeClass);
            storeRemove = storeClass.getMethod("remove", clientWpClass, boolean.class, scopeClass);
            storeGet = optionalMethod(storeClass, "get", String.class);
        }

        @Nullable
        @Override
        public Object store() throws ReflectiveOperationException {
            return storeGetInstance.invoke(null);
        }

        @Override
        public Object create(MapWaypoints.Mark mark, int y) throws ReflectiveOperationException {
            Object pos = blockPosCtor.newInstance(mark.x, y, mark.z);
            Object wp = createWaypoint.invoke(null, Tags.MOD_ID, pos, mark.name, mark.dimension, false);
            if (setColor != null) {
                setColor.invoke(wp, mark.predicted ? PREDICTED_COLOR_RGB : COLOR_RGB);
            }
            if (setPersistent != null) {
                setPersistent.invoke(wp, false);
            }
            return wp;
        }

        @Override
        public void add(Object store, Object waypoint) throws ReflectiveOperationException {
            storeSave.invoke(store, waypoint, false, scopeSelf.invoke(null));
        }

        @Override
        public void remove(Object store, Object waypoint) throws ReflectiveOperationException {
            storeRemove.invoke(store, waypoint, false, scopeSelf.invoke(null));
        }

        @Override
        public boolean exists(Object store, Object waypoint) throws ReflectiveOperationException {
            if (storeGet == null || getId == null) {
                return true;
            }
            Object id = getId.invoke(waypoint);
            return id != null && storeGet.invoke(store, id) != null;
        }
    }

}
