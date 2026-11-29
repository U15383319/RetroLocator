package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.IStructureSource;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.locate.MapGenStructureTracker;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.mixin.MapGenBaseAccessor;
import com.cosmos.retrolocater.mixin.MapGenStructureAccessor;
import com.cosmos.retrolocater.util.ModOwnerLookup;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.MapGenStructureIO;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.registry.VillagerRegistry;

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
 * Pieces other mods add to vanilla villages (through VillagerRegistry), e.g. Waystones' village waystone. A
 * village's whole layout, every piece included, follows from the seed and the biomes: the terrain only sets the
 * height. So the layout of a village that hasn't generated is worked out exactly as MapGenStructure would when its
 * chunk generates, and the pieces are found in unexplored areas too. Ids are the names the pieces are saved under,
 * e.g. waystones:village_waystone.
 */
public final class VillageComponentSource implements IStructureSource {

    /**
     * How far (in blocks) a village's pieces can be from the chunk it starts in
     */
    private static final int VILLAGE_REACH = 128;

    private static VillageComponentSource instance;

    private final Map<Class<?>, String> componentNames;
    private final Map<?, ?> handlers;
    /**
     * Modded pieces of each village, by dimension and the chunk the village starts in
     */
    private final Map<Integer, Map<Long, List<Piece>>> pieces = new HashMap<>();

    @SuppressWarnings("unchecked")
    private VillageComponentSource() throws ReflectiveOperationException {
        componentNames = ObfuscationReflectionHelper.getPrivateValue(MapGenStructureIO.class, null, "componentClassToNameMap", "field_143037_d");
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
        // Waystones' desert villages place a template of their own for the same piece
        if (Loader.isModLoaded("waystones")) {
            RetroLocaterConfig.disableForCompat("waystones:desert_village_waystone");
        }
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
        // Working out villages is only worth it for a piece that was asked for
        if (possibleIds().stream().noneMatch(matches)) {
            return;
        }
        for (MapGenStructure village : villages(world)) {
            search(world, village, matches, origin, candidates);
        }
    }

    /**
     * The pieces mods have registered for villages
     */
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

    /**
     * Square rings of chunks outwards, until no village starting further out can have a piece closer than the
     * nearest one found
     */
    private void search(WorldServer world, MapGenStructure village, Predicate<String> matches, BlockPos origin, Consumer<BlockPos> candidates) {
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
                            long x = piece.position.getX() - origin.getX();
                            long z = piece.position.getZ() - origin.getZ();
                            best = Math.min(best, x * x + z * z);
                            candidates.accept(piece.position);
                        }
                    }
                }
            }
        }
    }

    /**
     * The modded pieces of the village starting in a chunk, if one does: the one already generated or loaded, or the
     * layout MapGenStructure#recursiveGenerate would make there, with its random seeded as MapGenBase#generate does
     */
    private List<Piece> piecesAt(WorldServer world, MapGenStructure village, int chunkX, int chunkZ) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        Map<Long, List<Piece>> known;
        synchronized (pieces) {
            known = pieces.computeIfAbsent(world.provider.getDimension(), d -> new HashMap<>());
        }
        List<Piece> cached = known.get(key);
        if (cached != null) {
            return cached;
        }
        MapGenStructureAccessor accessor = (MapGenStructureAccessor) village;
        StructureStart start = accessor.retrolocater$getStructureMap().get(key);
        if (start == null) {
            Random random = ((MapGenBaseAccessor) village).retrolocater$getRand();
            long seed = world.getSeed();
            random.setSeed(seed);
            long xFactor = random.nextLong();
            long zFactor = random.nextLong();
            random.setSeed(chunkX * xFactor ^ chunkZ * zFactor ^ seed);
            random.nextInt();
            // Most chunks start no village: cheap to tell, not worth remembering
            if (!accessor.retrolocater$canSpawnStructureAtCoords(chunkX, chunkZ)) {
                return Collections.emptyList();
            }
            start = accessor.retrolocater$getStructureStart(chunkX, chunkZ);
        }
        List<Piece> found = new ArrayList<>();
        if (start != null && start.isSizeableStructure()) {
            for (StructureComponent component : start.getComponents()) {
                String id = idOf(component.getClass(), MapGenStructureIO.getStructureComponentName(component));
                if (id != null) {
                    StructureBoundingBox box = component.getBoundingBox();
                    found.add(new Piece(id, new BlockPos((box.minX + box.maxX) >> 1, box.minY, (box.minZ + box.maxZ) >> 1)));
                }
            }
        }
        known.put(key, found);
        return found;
    }

    /**
     * A piece's id, null for vanilla pieces
     */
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
