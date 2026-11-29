package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.IStructureSource;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.util.ChunkCache;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Chocolate Quest Repoured dungeons. CQR builds its dungeons after the chunk has populated, a part at a time, so the
 * generic capture never sees them. Two things are read instead:
 * <ul>
 * <li>Where dungeons generated: CQR's own record of them (DungeonDataManager, saved with the world), which also covers
 * dungeons from before Retro Locator Almanac was installed.</li>
 * <li>Where they will: CQR decides from a random seeded with the seed and the chunk, its grids, the biome and its
 * config (WorldDungeonGenerator#getDungeonAt), none of it terrain. Calling that for chunks that haven't generated finds
 * them in unexplored areas, as CQR's own /cqr_locate_dungeon does. Only dungeons limited to a number per world, or
 * waiting for another dungeon to generate first, depend on what has generated so far.</li>
 * </ul>
 * Ids are "cqrepoured:&lt;dungeon&gt;", e.g. cqrepoured:Castle.
 */
public final class ChocolateQuestCompat implements IStructureSource {

    private static final String MOD_ID = "cqrepoured";

    private static ChocolateQuestCompat instance;

    private final Method getDungeonAt;
    private final Method canSpawnDungeonsInWorld;
    private final Object registry;
    private final Method getDungeons;
    private final Method getDungeonName;
    private final Method canSpawnInDim;
    private final Method getLocationsOfDungeon;
    private final Method isDungeonDependencyMissing;
    private final Method getSpawnLimit;
    private final Method isDungeonSpawnLimitMet;
    private final Field infoPos;
    /**
     * The dungeon CQR would put in each chunk that hasn't generated, by dimension; "" for none. At most this many
     * regions of 32 by 32 chunks per dimension, the least recently used ones dropped.
     */
    private static final int CACHED_REGIONS = 4096;
    private static final String NONE = "";
    private final Map<Integer, ChunkCache<String>> planned = new HashMap<>();
    /**
     * How many dungeons had generated when each dimension's plans were asked for: a dungeon waiting for another one
     * to generate first, or limited to a number per world, changes CQR's answer once one more generates
     */
    private final Map<Integer, Integer> plannedAfter = new HashMap<>();

    private ChocolateQuestCompat() throws ReflectiveOperationException {
        String generation = "team.cqr.cqrepoured.world.structure.generation.";
        Class<?> generator = Class.forName(generation + "WorldDungeonGenerator");
        getDungeonAt = generator.getMethod("getDungeonAt", World.class, int.class, int.class);
        canSpawnDungeonsInWorld = generator.getMethod("canSpawnDungeonsInWorld", World.class);
        Class<?> registryClass = Class.forName(generation + "DungeonRegistry");
        registry = registryClass.getMethod("getInstance").invoke(null);
        getDungeons = registryClass.getMethod("getDungeons");
        Class<?> dungeon = Class.forName(generation + "dungeons.DungeonBase");
        getDungeonName = dungeon.getMethod("getDungeonName");
        canSpawnInDim = dungeon.getMethod("canSpawnInDim", int.class);
        isDungeonDependencyMissing = dungeon.getMethod("isDungeonDependencyMissing", World.class);
        getSpawnLimit = dungeon.getMethod("getSpawnLimit");
        Class<?> dataManager = Class.forName(generation + "DungeonDataManager");
        getLocationsOfDungeon = dataManager.getMethod("getLocationsOfDungeon", World.class, dungeon);
        isDungeonSpawnLimitMet = dataManager.getMethod("isDungeonSpawnLimitMet", World.class, dungeon);
        infoPos = Class.forName(generation + "DungeonDataManager$DungeonInfo").getDeclaredField("pos");
        infoPos.setAccessible(true);
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.chocolateQuest || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            instance = new ChocolateQuestCompat();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            RetroLocater.LOGGER.warn("Unsupported Chocolate Quest Repoured version, its dungeons can't be located", e);
            return;
        }
        RetroLocaterAPI.registerSource(instance);
    }

    public static void clearCaches() {
        if (instance != null) {
            synchronized (instance.planned) {
                instance.planned.clear();
                instance.plannedAfter.clear();
            }
        }
    }

    @Override
    public String getName() {
        return "Chocolate Quest Repoured";
    }

    @Override
    public boolean findsUnexplored() {
        return true;
    }

    /**
     * CQR picks each grid cell's dungeon among the ones the dimension allows, weighted. While one of them waits for
     * another dungeon to generate first (the nether island for a nether city) or can still reach its limit per
     * world, that choice changes once it does, and a cell may then get another dungeon than planned now.
     */
    @Override
    public Reliability reliability(WorldServer world) {
        try {
            int dimension = world.provider.getDimension();
            for (Object dungeon : dungeons()) {
                if (!(Boolean) canSpawnInDim.invoke(dungeon, dimension)) {
                    continue;
                }
                if ((Boolean) isDungeonDependencyMissing.invoke(dungeon, world)
                        || (Integer) getSpawnLimit.invoke(dungeon) >= 0 && !(Boolean) isDungeonSpawnLimitMet.invoke(null, world, dungeon)) {
                    return Reliability.HIGH;
                }
            }
            return Reliability.EXACT;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return Reliability.HIGH;
        }
    }

    @Override
    public void collectIds(WorldServer world, Consumer<String> ids) {
        try {
            if (!(Boolean) canSpawnDungeonsInWorld.invoke(null, world)) {
                generated(world).keySet().forEach(ids);
                return;
            }
            Set<String> listed = new LinkedHashSet<>(generated(world).keySet());
            for (Object dungeon : dungeons()) {
                if ((Boolean) canSpawnInDim.invoke(dungeon, world.provider.getDimension())) {
                    listed.add(idOf(dungeon));
                }
            }
            listed.forEach(ids);
        } catch (ReflectiveOperationException | RuntimeException e) {
            RetroLocater.LOGGER.debug("Could not list Chocolate Quest Repoured dungeons", e);
        }
    }

    @Override
    public void locate(WorldServer world, Predicate<String> matches, BlockPos origin, boolean findUnexplored, Consumer<BlockPos> candidates) {
        try {
            Map<String, List<BlockPos>> generated = generated(world);
            int generatedCount = 0;
            for (Map.Entry<String, List<BlockPos>> entry : generated.entrySet()) {
                generatedCount += entry.getValue().size();
                if (matches.test(entry.getKey())) {
                    entry.getValue().forEach(candidates);
                }
            }
            boolean asked = false;
            for (Object dungeon : dungeons()) {
                asked |= matches.test(idOf(dungeon)) && (Boolean) canSpawnInDim.invoke(dungeon, world.provider.getDimension());
            }
            // The planned ones aren't generated yet, which the search may not want
            if (asked && SearchPolicy.forTier(reliability(world)) != SearchMode.GENERATED && (Boolean) canSpawnDungeonsInWorld.invoke(null, world)) {
                searchUnexplored(world, matches, origin, candidates, generatedCount);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            RetroLocater.LOGGER.warn("Could not locate Chocolate Quest Repoured dungeons", e);
        }
    }

    /**
     * Square rings of chunks outwards, asking CQR about the ones that haven't generated (the generated ones are in its
     * record), until no closer dungeon is possible
     */
    private void searchUnexplored(WorldServer world, Predicate<String> matches, BlockPos origin, Consumer<BlockPos> candidates, int generatedCount)
            throws ReflectiveOperationException {
        ChunkCache<String> known;
        int dimension = world.provider.getDimension();
        synchronized (planned) {
            if (!Integer.valueOf(generatedCount).equals(plannedAfter.put(dimension, generatedCount))) {
                planned.remove(dimension);
            }
            known = planned.computeIfAbsent(dimension, d -> new ChunkCache<>(NONE, CACHED_REGIONS));
        }
        int originChunkX = origin.getX() >> 4;
        int originChunkZ = origin.getZ() >> 4;
        int maxRing = RetroLocaterConfig.compat.predictionSearchRadius / 16;
        long best = Long.MAX_VALUE;
        for (int ring = 0; ring <= maxRing; ring++) {
            long ringDistance = Math.max(0, ring * 16L - 8);
            if (ringDistance * ringDistance > best) {
                return;
            }
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    int chunkX = originChunkX + dx;
                    int chunkZ = originChunkZ + dz;
                    String id = known.get(chunkX, chunkZ);
                    if (id == null) {
                        Object dungeon = getDungeonAt.invoke(null, world, chunkX, chunkZ);
                        id = dungeon == null ? NONE : idOf(dungeon);
                        known.put(chunkX, chunkZ, id);
                    }
                    if (!id.isEmpty() && matches.test(id) && !world.isChunkGeneratedAt(chunkX, chunkZ)) {
                        BlockPos middle = new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8);
                        if (SearchPolicy.isExcluded(middle)) {
                            continue;
                        }
                        long x = middle.getX() - origin.getX();
                        long z = middle.getZ() - origin.getZ();
                        best = Math.min(best, x * x + z * z);
                        candidates.accept(middle);
                    }
                }
            }
        }
    }

    /**
     * CQR's record of the dungeons it generated in this world, by id
     */
    private Map<String, List<BlockPos>> generated(WorldServer world) throws ReflectiveOperationException {
        Map<String, List<BlockPos>> found = new HashMap<>();
        for (Object dungeon : dungeons()) {
            Collection<?> locations;
            try {
                locations = (Collection<?>) getLocationsOfDungeon.invoke(null, world, dungeon);
            } catch (ReflectiveOperationException e) {
                // No record for a world CQR hasn't loaded its data for
                return found;
            }
            if (locations == null) {
                continue;
            }
            for (Object location : new ArrayList<>(locations)) {
                BlockPos pos = (BlockPos) infoPos.get(location);
                if (pos != null) {
                    found.computeIfAbsent(idOf(dungeon), k -> new ArrayList<>()).add(pos);
                }
            }
        }
        return found;
    }

    private Collection<?> dungeons() throws ReflectiveOperationException {
        return new ArrayList<>((Collection<?>) getDungeons.invoke(registry));
    }

    private String idOf(Object dungeon) throws ReflectiveOperationException {
        return StructureQuery.toId(MOD_ID, (String) getDungeonName.invoke(dungeon));
    }

}
