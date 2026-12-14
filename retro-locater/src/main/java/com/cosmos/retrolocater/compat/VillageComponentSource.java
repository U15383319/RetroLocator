package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.IStructureSource;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.locate.MapGenStructureTracker;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.mixin.MapGenBaseAccessor;
import com.cosmos.retrolocater.mixin.MapGenStructureAccessor;
import com.cosmos.retrolocater.util.ChunkKey;
import com.cosmos.retrolocater.util.ModOwnerLookup;
import cpw.mods.fml.common.registry.VillagerRegistry;
import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.MapGenStructureIO;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Pieces mods add to 1.7.10 vanilla villages via VillagerRegistry (Tinkers' Construct, Thaumcraft,
 * Railcraft, Forestry, Witchery, Immersive Engineering, BuildCraft, etc.). Replays village layout
 * deterministically from the world seed so modded village buildings are found in unexplored villages too.
 */
public final class VillageComponentSource implements IStructureSource {

    private static final int VILLAGE_REACH = 128;

    private static VillageComponentSource instance;

    private final Map<Class<?>, String> componentNames;
    private final Map<?, ?> handlers;
    private final Map<Integer, Map<Long, List<Piece>>> pieces = new HashMap<>();

    @SuppressWarnings("unchecked")
    private VillageComponentSource() throws ReflectiveOperationException {
        componentNames = ReflectionHelper.getPrivateValue(MapGenStructureIO.class, null, "field_143037_d");
        Field field = VillagerRegistry.class.getDeclaredField("villageCreationHandlers");
        field.setAccessible(true);
        handlers = (Map<?, ?>) field.get(VillagerRegistry.instance());
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.villagePieces) {
            return;
        }
        try {
            instance = new VillageComponentSource();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            RetroLocater.LOGGER.warn("Pieces other mods add to villages can't be located", e);
            return;
        }
        RetroLocaterAPI.registerSource(instance);
    }

    public static void clearCaches() {
        if (instance != null) {
            synchronized (instance.pieces) {
                instance.pieces.clear();
            }
        }
    }

    @Override
    public String getName() {
        return "village pieces";
    }

    @Override
    public boolean findsUnexplored() {
        return true;
    }

    @Override
    public void collectIds(WorldServer world, Consumer<String> ids) {
        if (!villages(world).isEmpty()) {
            possibleIds().forEach(ids);
        }
    }

    @Override
    public void locate(WorldServer world, Predicate<String> matches, BlockPos origin, boolean findUnexplored, Consumer<BlockPos> candidates) {
        if (possibleIds().stream().noneMatch(matches)) {
            return;
        }
        for (MapGenStructure village : villages(world)) {
            search(world, village, matches, origin, candidates);
        }
    }

    private Set<String> possibleIds() {
        Set<String> ids = new LinkedHashSet<>();
        for (Object handler : new ArrayList<>(handlers.values())) {
            Class<?> piece = ((VillagerRegistry.IVillageCreationHandler) handler).getComponentClass();
            String id = idOf(piece, componentNames.get(piece));
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    private static List<MapGenStructure> villages(WorldServer world) {
        List<MapGenStructure> villages = new ArrayList<>();
        if (world.getWorldInfo().isMapFeaturesEnabled()) {
            for (MapGenStructure structure : MapGenStructureTracker.generators(world)) {
                if (structure instanceof MapGenVillage) {
                    villages.add(structure);
                }
            }
        }
        return villages;
    }

    private void search(WorldServer world, MapGenStructure village, Predicate<String> matches, BlockPos origin, Consumer<BlockPos> candidates) {
        ((MapGenBaseAccessor) village).retrolocater$setWorld(world);
        ((MapGenStructureAccessor) village).retrolocater$initializeStructureData(world);
        int originChunkX = origin.getX() >> 4;
        int originChunkZ = origin.getZ() >> 4;
        int maxRing = RetroLocaterConfig.compat.predictionSearchRadius / 16;
        long best = Long.MAX_VALUE;
        for (int ring = 0; ring <= maxRing; ring++) {
            long ringDistance = Math.max(0, (ring - 1) * 16L - VILLAGE_REACH);
            if (ringDistance * ringDistance > best) {
                return;
            }
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    for (Piece piece : piecesAt(world, village, originChunkX + dx, originChunkZ + dz)) {
                        if (matches.test(piece.id) && SearchPolicy.allowsExact(world, piece.position) && !SearchPolicy.isExcluded(piece.position)) {
                            long x = (long) piece.position.getX() - origin.getX();
                            long z = (long) piece.position.getZ() - origin.getZ();
                            best = Math.min(best, x * x + z * z);
                            candidates.accept(piece.position);
                        }
                    }
                }
            }
        }
    }

    private List<Piece> piecesAt(WorldServer world, MapGenStructure village, int chunkX, int chunkZ) {
        long key = ChunkKey.asLong(chunkX, chunkZ);
        Map<Long, List<Piece>> known;
        synchronized (pieces) {
            known = pieces.computeIfAbsent(world.provider.dimensionId, d -> new HashMap<>());
        }
        List<Piece> cached = known.get(key);
        if (cached != null) {
            return cached;
        }
        MapGenStructureAccessor accessor = (MapGenStructureAccessor) village;
        Object existingObj = accessor.retrolocater$getStructureMap().get(ChunkCoordIntPair.chunkXZ2Int(chunkX, chunkZ));
        StructureStart start = existingObj instanceof StructureStart ? (StructureStart) existingObj : null;
        if (start == null) {
            synchronized (village) {
                Random random = ((MapGenBaseAccessor) village).retrolocater$getRand();
                long seed = world.getSeed();
                random.setSeed(seed);
                long xFactor = random.nextLong();
                long zFactor = random.nextLong();
                random.setSeed((long) chunkX * xFactor ^ (long) chunkZ * zFactor ^ seed);
                random.nextInt();
                if (!accessor.retrolocater$canSpawnStructureAtCoords(chunkX, chunkZ)) {
                    return Collections.emptyList();
                }
                start = accessor.retrolocater$getStructureStart(chunkX, chunkZ);
            }
        }
        List<Piece> found = new ArrayList<>();
        if (start != null && start.isSizeableStructure()) {
            for (Object obj : start.getComponents()) {
                if (!(obj instanceof StructureComponent)) {
                    continue;
                }
                StructureComponent component = (StructureComponent) obj;
                String id = idOf(component.getClass(), MapGenStructureIO.func_143036_a(component));
                if (id != null) {
                    StructureBoundingBox box = component.getBoundingBox();
                    found.add(new Piece(id, new BlockPos((box.minX + box.maxX) >> 1, box.minY, (box.minZ + box.maxZ) >> 1)));
                }
            }
        }
        known.put(key, found);
        return found;
    }

    @Nullable
    private static String idOf(Class<?> piece, @Nullable String name) {
        if (name == null || name.isEmpty() || piece.getName().startsWith("net.minecraft.")) {
            return null;
        }
        return StructureQuery.hasNamespace(name) ? name : StructureQuery.toId(ModOwnerLookup.ownerOf(piece), name);
    }

    private static final class Piece {
        final String id;
        final BlockPos position;

        Piece(String id, BlockPos position) {
            this.id = id;
            this.position = position;
        }
    }

}
