package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.mixin.MapGenBaseAccessor;
import com.cosmos.retrolocater.record.StructureRecordData;
import com.cosmos.retrolocater.util.ModOwnerLookup;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.IChunkGenerator;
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
 * Finds the MapGenStructures that can answer /locate in a dimension. Every MapGenStructure has to implement
 * getNearestStructurePos, so any of them can answer, even when the chunk generator that drives it (or a mod
 * event handler) never exposes it to vanilla's lookup. Instances are found three ways:
 * <ul>
 * <li>seen calling generateStructure in that dimension during this session</li>
 * <li>held in a field of the dimension's chunk generator (directly, or in a collection, map or array)</li>
 * <li>any live instance of a class that generated in that dimension before, remembered in the save. This covers
 * explored worlds after a restart, when a mod's event handler drives the structure.</li>
 * </ul>
 */
public final class MapGenStructureTracker {

    private static final Set<MapGenStructure> ALL = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<Integer, Set<MapGenStructure>> BY_DIMENSION = new HashMap<>();
    private static final Map<Class<?>, List<Field>> WRAPPER_FIELDS = new ConcurrentHashMap<>();

    private MapGenStructureTracker() {
    }

    public static void onCreated(MapGenStructure structure) {
        synchronized (ALL) {
            ALL.add(structure);
        }
    }

    public static void track(World world, MapGenStructure structure) {
        if (world.isRemote || !RetroLocaterConfig.mapGenStructures.enabled) {
            return;
        }
        boolean added;
        synchronized (BY_DIMENSION) {
            added = BY_DIMENSION.computeIfAbsent(world.provider.getDimension(), d -> Collections.newSetFromMap(new WeakHashMap<>())).add(structure);
        }
        if (added) {
            StructureRecordData.get(world).addMapGenClass(structure.getClass().getName());
        }
    }

    public static void clear() {
        synchronized (BY_DIMENSION) {
            BY_DIMENSION.clear();
        }
    }

    public static void locate(WorldServer world, StructureQuery query, BlockPos origin, boolean findUnexplored, NearestResult result) {
        if (!RetroLocaterConfig.mapGenStructures.enabled) {
            return;
        }
        // Vanilla's structures too are then replayed, so only the ones in generated chunks count
        boolean onlyGenerated = SearchPolicy.exactOnlyGenerated();
        for (Map.Entry<String, MapGenStructure> entry : candidates(world).entrySet()) {
            if (!query.matches(entry.getKey())) {
                continue;
            }
            MapGenStructure structure = entry.getValue();
            try {
                bind(structure, world);
                MapGenStructure replayable = replayable(structure, onlyGenerated);
                if (replayable != null) {
                    result.offer(MapGenReplay.nearest(replayable, world, origin, findUnexplored, onlyGenerated, replayRadius()));
                    continue;
                }
                // The chunk generator driving a structure may know a better answer than the structure itself
                // (Twilight Forest does), it just wanted a different name than the player typed
                BlockPos pos = locateNonReplayable(world, structure, entry.getKey(), origin, findUnexplored);
                if (pos != null && SearchPolicy.isExcluded(pos)) {
                    StructureLocateHandler.probeExcluded(origin, result, probe -> {
                        BlockPos candidate = locateNonReplayable(world, structure, entry.getKey(), probe, findUnexplored);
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

    /**
     * Whether a query names a modded structure whose generation is replayed: its own getNearestStructurePos, and the
     * chunk generator's answer built on it, can't be trusted, so /locate shouldn't take vanilla's answer
     */
    public static boolean replaysQuery(WorldServer world, StructureQuery query) {
        if (!RetroLocaterConfig.mapGenStructures.enabled) {
            return false;
        }
        for (Map.Entry<String, MapGenStructure> entry : candidates(world).entrySet()) {
            if (query.matches(entry.getKey()) && replayable(entry.getValue(), false) != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * The generator to replay (see MapGenReplay) for a modded structure, null to ask the structure itself
     *
     * @param anyKind vanilla's too, which otherwise answer for themselves
     */
    @Nullable
    private static MapGenStructure replayable(MapGenStructure structure, boolean anyKind) {
        String name;
        try {
            name = structure.getStructureName();
        } catch (Exception e) {
            return null;
        }
        MapGenStructure unwrapped = name == null ? structure : unwrap(structure, name);
        return (anyKind || MapGenReplay.isModded(unwrapped)) && MapGenReplay.canReplay(unwrapped) ? unwrapped : null;
    }

    /**
     * How far replayed structures are searched for, in chunks
     */
    public static int replayRadius() {
        return RetroLocaterConfig.compat.predictionSearchRadius / 16;
    }

    /**
     * Structure generators only learn their world when they first generate something in a session, and some
     * (vanilla's nether fortress) throw when asked to locate before that, e.g. right after a restart. Hands the
     * world to the generators of this dimension, and to the generators they wrap, that don't have one yet.
     */
    public static void bindWorld(WorldServer world) {
        List<MapGenStructure> owned = new ArrayList<>();
        synchronized (BY_DIMENSION) {
            Set<MapGenStructure> tracked = BY_DIMENSION.get(world.provider.getDimension());
            if (tracked != null) {
                owned.addAll(tracked);
            }
        }
        owned.addAll(scanChunkGenerator(world));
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
            String name;
            try {
                name = structure.getStructureName();
            } catch (Exception e) {
                return;
            }
            structure = name == null ? null : wrappedBy(structure, name);
        }
    }

    @Nullable
    private static BlockPos locateNonReplayable(WorldServer world, MapGenStructure structure, String id, BlockPos origin, boolean findUnexplored) {
        BlockPos pos = askChunkGenerator(world, structure.getStructureName(), origin, findUnexplored);
        if (pos == null) {
            pos = askChunkGenerator(world, id, origin, findUnexplored);
        }
        if (pos == null) {
            pos = structure.getNearestStructurePos(world, origin, findUnexplored);
        }
        return pos;
    }

    private static BlockPos askChunkGenerator(WorldServer world, String name, BlockPos origin, boolean findUnexplored) {
        try {
            return world.getChunkProvider().getNearestStructurePos(world, name, origin, findUnexplored);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * The structure generators known in a dimension, one per structure, unwrapped and bound to the world
     */
    public static List<MapGenStructure> generators(WorldServer world) {
        List<MapGenStructure> generators = new ArrayList<>();
        if (!RetroLocaterConfig.mapGenStructures.enabled) {
            return generators;
        }
        for (MapGenStructure structure : candidates(world).values()) {
            bind(structure, world);
            String name;
            try {
                name = structure.getStructureName();
            } catch (Exception e) {
                continue;
            }
            MapGenStructure unwrapped = name == null ? structure : unwrap(structure, name);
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

    /**
     * One instance per structure id, in order of preference.
     */
    private static Map<String, MapGenStructure> candidates(WorldServer world) {
        Map<String, MapGenStructure> byId = new LinkedHashMap<>();
        synchronized (BY_DIMENSION) {
            Set<MapGenStructure> tracked = BY_DIMENSION.get(world.provider.getDimension());
            if (tracked != null) {
                addAll(byId, new ArrayList<>(tracked));
            }
        }
        addAll(byId, scanChunkGenerator(world));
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

    private static void addAll(Map<String, MapGenStructure> byId, Collection<MapGenStructure> structures) {
        for (MapGenStructure structure : structures) {
            String id = idOf(structure);
            if (id != null && !byId.containsKey(id) && !RetroLocaterConfig.isStructureDisabled(id)) {
                byId.put(id, structure);
            }
        }
    }

    private static List<MapGenStructure> scanChunkGenerator(WorldServer world) {
        List<MapGenStructure> found = new ArrayList<>();
        ChunkProviderServer provider = world.getChunkProvider();
        if (provider != null && provider.chunkGenerator != null) {
            scanFields(provider.chunkGenerator, found, Collections.newSetFromMap(new IdentityHashMap<>()), 2);
        }
        return found;
    }

    /**
     * Collects MapGenStructures held by an object's fields, looking into collections, maps and arrays, and
     * into chunk generators that wrap other chunk generators.
     */
    private static void scanFields(Object owner, List<MapGenStructure> found, Set<Object> visited, int generatorDepth) {
        if (!visited.add(owner)) {
            return;
        }
        for (Class<?> clazz = owner.getClass(); clazz != null && clazz != Object.class; clazz = clazz.getSuperclass()) {
            for (Field field : clazz.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                    continue;
                }
                Object value;
                try {
                    field.setAccessible(true);
                    value = field.get(owner);
                } catch (Exception | LinkageError e) {
                    continue;
                }
                collect(value, found, visited, generatorDepth);
            }
        }
    }

    private static void collect(Object value, List<MapGenStructure> found, Set<Object> visited, int generatorDepth) {
        if (value instanceof MapGenStructure) {
            found.add((MapGenStructure) value);
        } else if (value instanceof IChunkGenerator && generatorDepth > 0) {
            scanFields(value, found, visited, generatorDepth - 1);
        } else if (value instanceof Map) {
            for (Object element : snapshot(((Map<?, ?>) value).values())) {
                collectShallow(element, found);
            }
        } else if (value instanceof Collection) {
            for (Object element : snapshot((Collection<?>) value)) {
                collectShallow(element, found);
            }
        } else if (value instanceof Object[]) {
            for (Object element : (Object[]) value) {
                collectShallow(element, found);
            }
        }
    }

    private static void collectShallow(Object value, List<MapGenStructure> found) {
        if (value instanceof MapGenStructure) {
            found.add((MapGenStructure) value);
        }
    }

    private static List<Object> snapshot(Collection<?> collection) {
        try {
            return new ArrayList<>(collection);
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private static String idOf(MapGenStructure structure) {
        String name;
        try {
            name = structure.getStructureName();
        } catch (Exception e) {
            return null;
        }
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        // Some mods name their structures with their namespace already (Atum's "atum:pyramid")
        if (StructureQuery.hasNamespace(name)) {
            return name.trim().replace(' ', '_');
        }
        return StructureQuery.toId(ModOwnerLookup.ownerOf(unwrap(structure, name).getClass()), name);
    }

    /**
     * Some mods replace a structure generator with a wrapper that holds the original and forwards to it
     * (Recurrent Complex does this to vanilla villages, strongholds...). Such a structure belongs to the mod of
     * the wrapped generator, not to the wrapper's.
     */
    private static MapGenStructure unwrap(MapGenStructure structure, String name) {
        for (int depth = 0; depth < 4; depth++) {
            MapGenStructure wrapped = wrappedBy(structure, name);
            if (wrapped == null) {
                return structure;
            }
            structure = wrapped;
        }
        return structure;
    }

    private static MapGenStructure wrappedBy(MapGenStructure structure, String name) {
        for (Field field : wrapperFields(structure.getClass())) {
            try {
                Object value = field.get(structure);
                if (value instanceof MapGenStructure && value != structure && name.equals(((MapGenStructure) value).getStructureName())) {
                    return (MapGenStructure) value;
                }
            } catch (Exception | LinkageError ignored) {
            }
        }
        return null;
    }

    /**
     * Instance fields of type MapGenStructure declared below MapGenStructure itself
     */
    private static List<Field> wrapperFields(Class<?> clazz) {
        return WRAPPER_FIELDS.computeIfAbsent(clazz, c -> {
            List<Field> fields = new ArrayList<>();
            for (Class<?> current = c; current != null && current != MapGenStructure.class; current = current.getSuperclass()) {
                for (Field field : current.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers()) && MapGenStructure.class.isAssignableFrom(field.getType())) {
                        try {
                            field.setAccessible(true);
                            fields.add(field);
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
            return fields;
        });
    }

}
