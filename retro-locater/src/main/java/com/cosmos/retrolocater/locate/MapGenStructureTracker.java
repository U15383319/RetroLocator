package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.mixin.MapGenBaseAccessor;
import com.cosmos.retrolocater.record.StructureRecordData;
import com.cosmos.retrolocater.util.ModOwnerLookup;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.structure.MapGenStructure;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Discovers active MapGenStructure instances in each dimension (from generation calls,
 * chunk provider fields, and previously recorded class names) and replays or queries them.
 */
public final class MapGenStructureTracker {

    private static final Set<MapGenStructure> ALL = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<Integer, Set<MapGenStructure>> BY_DIMENSION = new HashMap<>();
    private static final Map<Class<?>, List<Field>> WRAPPER_FIELDS = new ConcurrentHashMap<>();
    private static final Map<IChunkProvider, List<MapGenStructure>> PROVIDER_SCAN_CACHE = new WeakHashMap<>();

    private MapGenStructureTracker() {
    }

    public static void onCreated(MapGenStructure structure) {
        synchronized (ALL) {
            ALL.add(structure);
        }
    }

    public static void track(World world, MapGenStructure structure) {
        if (world == null || world.isRemote || !RetroLocaterConfig.mapGenStructures.enabled) {
            return;
        }
        boolean added;
        synchronized (BY_DIMENSION) {
            added = BY_DIMENSION.computeIfAbsent(world.provider.dimensionId, d -> Collections.newSetFromMap(new WeakHashMap<>())).add(structure);
        }
        if (added) {
            StructureRecordData.get(world).addMapGenClass(structure.getClass().getName());
        }
    }

    public static void clear() {
        synchronized (BY_DIMENSION) {
            BY_DIMENSION.clear();
        }
        synchronized (PROVIDER_SCAN_CACHE) {
            PROVIDER_SCAN_CACHE.clear();
        }
    }

    public static void locate(WorldServer world, StructureQuery query, BlockPos origin, boolean findUnexplored, NearestResult result) {
        if (!RetroLocaterConfig.mapGenStructures.enabled) {
            return;
        }
        boolean onlyGenerated = SearchPolicy.exactOnlyGenerated();
        for (Map.Entry<String, MapGenStructure> entry : candidates(world).entrySet()) {
            if (!query.matches(entry.getKey())) {
                continue;
            }
            MapGenStructure structure = entry.getValue();
            try {
                bind(structure, world);
                MapGenStructure unwrapped = unwrap(structure);
                if (MapGenReplay.canReplay(unwrapped)) {
                    result.offer(MapGenReplay.nearest(unwrapped, world, origin, findUnexplored, onlyGenerated, replayRadius()));
                    continue;
                }
                BlockPos pos = locateNonReplayable(world, structure, entry.getKey(), origin);
                if (pos != null && SearchPolicy.isExcluded(pos)) {
                    StructureLocateHandler.probeExcluded(origin, result, probe -> {
                        BlockPos candidate = locateNonReplayable(world, structure, entry.getKey(), probe);
                        return candidate != null && SearchPolicy.allowsExact(world, candidate) ? candidate : null;
                    });
                } else if (pos != null && SearchPolicy.allowsExact(world, pos)) {
                    result.offer(pos);
                }
            } catch (Exception e) {
                RetroLocater.LOGGER.warn("{} ({}) failed to locate a structure", entry.getKey(), structure.getClass().getName(), e);
            }
        }
    }

    public static int replayRadius() {
        return RetroLocaterConfig.compat.predictionSearchRadius / 16;
    }

    public static void bindWorld(WorldServer world) {
        List<MapGenStructure> owned = new ArrayList<>();
        synchronized (BY_DIMENSION) {
            Set<MapGenStructure> tracked = BY_DIMENSION.get(world.provider.dimensionId);
            if (tracked != null) {
                owned.addAll(tracked);
            }
        }
        owned.addAll(scanChunkProvider(world));
        for (MapGenStructure structure : owned) {
            bind(structure, world);
        }
    }

    private static void bind(MapGenStructure structure, World world) {
        for (int depth = 0; structure != null && depth < 4; depth++) {
            MapGenBaseAccessor accessor = (MapGenBaseAccessor) structure;
            if (accessor.retrolocater$getWorld() == null) {
                accessor.retrolocater$setWorld(world);
            }
            String name = safeStructureName(structure);
            structure = name == null ? null : wrappedBy(structure, name);
        }
    }

    @Nullable
    private static BlockPos locateNonReplayable(WorldServer world, MapGenStructure structure, String id, BlockPos origin) {
        String rawName = safeStructureName(structure);
        BlockPos pos = rawName == null ? null : askChunkProvider(world, rawName, origin);
        if (pos == null) {
            pos = askChunkProvider(world, id, origin);
        }
        if (pos == null) {
            ChunkPosition cp = structure.func_151545_a(world, origin.getX(), origin.getY(), origin.getZ());
            pos = cp == null ? null : BlockPos.from(cp);
        }
        return pos;
    }

    @Nullable
    private static BlockPos askChunkProvider(WorldServer world, String name, BlockPos origin) {
        try {
            ChunkPosition cp = world.theChunkProviderServer.func_147416_a(world, name, origin.getX(), origin.getY(), origin.getZ());
            return cp == null ? null : BlockPos.from(cp);
        } catch (Exception e) {
            return null;
        }
    }

    public static List<MapGenStructure> generators(WorldServer world) {
        List<MapGenStructure> generators = new ArrayList<>();
        if (!RetroLocaterConfig.mapGenStructures.enabled) {
            return generators;
        }
        for (MapGenStructure structure : candidates(world).values()) {
            bind(structure, world);
            MapGenStructure unwrapped = unwrap(structure);
            if (!generators.contains(unwrapped)) {
                generators.add(unwrapped);
            }
        }
        return generators;
    }

    public static void collectIds(WorldServer world, Collection<String> ids) {
        if (RetroLocaterConfig.mapGenStructures.enabled) {
            ids.addAll(candidates(world).keySet());
        }
    }

    private static Map<String, MapGenStructure> candidates(WorldServer world) {
        Map<String, MapGenStructure> byId = new LinkedHashMap<>();
        synchronized (BY_DIMENSION) {
            Set<MapGenStructure> tracked = BY_DIMENSION.get(world.provider.dimensionId);
            if (tracked != null) {
                addAll(byId, new ArrayList<>(tracked));
            }
        }
        addAll(byId, scanChunkProvider(world));
        Set<String> knownClasses = StructureRecordData.get(world).getMapGenClasses();
        if (!knownClasses.isEmpty()) {
            List<MapGenStructure> live = new ArrayList<>();
            synchronized (ALL) {
                for (MapGenStructure structure : ALL) {
                    if (knownClasses.contains(structure.getClass().getName())) {
                        live.add(structure);
                    }
                }
            }
            addAll(byId, live);
        }
        return byId;
    }

    private static void addAll(Map<String, MapGenStructure> byId, List<MapGenStructure> structures) {
        for (MapGenStructure structure : structures) {
            String rawName = safeStructureName(structure);
            if (rawName == null || rawName.trim().isEmpty()) {
                continue;
            }
            String id = StructureQuery.hasNamespace(rawName)
                    ? rawName
                    : StructureQuery.toId(ModOwnerLookup.ownerOf(unwrap(structure).getClass()), rawName);
            if (!RetroLocaterConfig.isStructureDisabled(id)) {
                byId.putIfAbsent(id, structure);
            }
        }
    }

    @Nullable
    private static String safeStructureName(MapGenStructure structure) {
        try {
            return structure.func_143025_a();
        } catch (Exception e) {
            return null;
        }
    }

    private static List<MapGenStructure> scanChunkProvider(WorldServer world) {
        ChunkProviderServer serverProvider = world.theChunkProviderServer;
        if (serverProvider == null || serverProvider.currentChunkProvider == null) {
            return Collections.emptyList();
        }
        IChunkProvider provider = serverProvider.currentChunkProvider;
        synchronized (PROVIDER_SCAN_CACHE) {
            List<MapGenStructure> cached = PROVIDER_SCAN_CACHE.get(provider);
            if (cached != null) {
                return cached;
            }
        }
        List<MapGenStructure> found = new ArrayList<>();
        Set<Object> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        collectFromObject(provider, found, visited, 0);
        List<MapGenStructure> immutable = Collections.unmodifiableList(found);
        synchronized (PROVIDER_SCAN_CACHE) {
            PROVIDER_SCAN_CACHE.put(provider, immutable);
        }
        return immutable;
    }

    private static void collectFromObject(@Nullable Object target, List<MapGenStructure> found, Set<Object> visited, int depth) {
        if (target == null || depth > 3 || !visited.add(target)) {
            return;
        }
        if (target instanceof MapGenStructure) {
            found.add((MapGenStructure) target);
            return;
        }
        if (target instanceof Collection) {
            Collection<?> coll = (Collection<?>) target;
            if (coll.size() > 256) {
                return;
            }
            for (Object item : coll) {
                collectFromObject(item, found, visited, depth + 1);
            }
            return;
        }
        if (target instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) target;
            if (map.size() > 256) {
                return;
            }
            for (Object item : map.values()) {
                collectFromObject(item, found, visited, depth + 1);
            }
            return;
        }
        if (target instanceof Object[]) {
            Object[] arr = (Object[]) target;
            if (arr.length > 256) {
                return;
            }
            for (Object item : arr) {
                collectFromObject(item, found, visited, depth + 1);
            }
            return;
        }
        if (!(target instanceof IChunkProvider) && depth > 1) {
            return;
        }
        for (Class<?> c = target.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                    continue;
                }
                Class<?> type = field.getType();
                if (!MapGenStructure.class.isAssignableFrom(type)
                        && !IChunkProvider.class.isAssignableFrom(type)
                        && !Collection.class.isAssignableFrom(type)
                        && !Map.class.isAssignableFrom(type)
                        && !type.isArray()) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    collectFromObject(field.get(target), found, visited, depth + 1);
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static MapGenStructure unwrap(MapGenStructure structure) {
        String name = safeStructureName(structure);
        if (name == null) {
            return structure;
        }
        MapGenStructure current = structure;
        for (int depth = 0; depth < 4; depth++) {
            MapGenStructure inner = wrappedBy(current, name);
            if (inner == null || inner == current) {
                return current;
            }
            current = inner;
        }
        return current;
    }

    @Nullable
    private static MapGenStructure wrappedBy(MapGenStructure wrapper, String expectedName) {
        List<Field> fields = WRAPPER_FIELDS.computeIfAbsent(wrapper.getClass(), clazz -> {
            List<Field> list = new ArrayList<>();
            for (Class<?> c = clazz; c != null && c != MapGenStructure.class; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers()) && MapGenStructure.class.isAssignableFrom(field.getType())) {
                        field.setAccessible(true);
                        list.add(field);
                    }
                }
            }
            return list;
        });
        for (Field field : fields) {
            try {
                Object value = field.get(wrapper);
                if (value instanceof MapGenStructure && value != wrapper) {
                    String innerName = safeStructureName((MapGenStructure) value);
                    if (expectedName.equals(innerName)) {
                        return (MapGenStructure) value;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

}
