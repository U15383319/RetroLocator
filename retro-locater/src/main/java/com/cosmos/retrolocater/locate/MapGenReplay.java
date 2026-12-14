package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.mixin.MapGenBaseAccessor;
import com.cosmos.retrolocater.mixin.MapGenScatteredFeatureAccessor;
import com.cosmos.retrolocater.mixin.MapGenStructureAccessor;
import com.cosmos.retrolocater.mixin.MapGenVillageAccessor;
import com.cosmos.retrolocater.util.ChunkCache;
import com.cosmos.retrolocater.util.ChunkStatus;
import net.minecraft.block.Block;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.MapGenBase;
import net.minecraft.world.gen.structure.MapGenNetherBridge;
import net.minecraft.world.gen.structure.MapGenScatteredFeature;
import net.minecraft.world.gen.structure.MapGenStronghold;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraft.world.gen.structure.StructureStart;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds 1.7.10 MapGenStructure instances from the world seed, including unexplored chunks.
 * Provides fast O(rings^2) grid/region scans for vanilla Stronghold, Village, Temple, and Fortress,
 * and falls back to exact chunk-by-chunk MapGenBase seed replay for Mineshaft and modded structures.
 */
public final class MapGenReplay {

    private static final Map<Class<?>, Boolean> REPLAYABLE = new ConcurrentHashMap<>();
    private static final int CACHED_REGIONS = 4096;
    private static final Map<MapGenStructure, ChunkCache<Boolean>> STARTS = new WeakHashMap<>();

    private MapGenReplay() {
    }

    public static boolean canReplay(MapGenStructure structure) {
        return REPLAYABLE.computeIfAbsent(structure.getClass(), MapGenReplay::decidesAsMapGenBase);
    }

    private static boolean decidesAsMapGenBase(Class<?> clazz) {
        for (Class<?> c = clazz; c != MapGenStructure.class && c != null; c = c.getSuperclass()) {
            for (Method method : c.getDeclaredMethods()) {
                if ("func_151539_a".equals(method.getName())
                        && Arrays.equals(method.getParameterTypes(), new Class<?>[]{IChunkProvider.class, World.class, int.class, int.class, Block[].class})) {
                    return false;
                }
            }
        }
        return true;
    }

    public static void clear() {
        synchronized (STARTS) {
            STARTS.clear();
        }
    }

    @Nullable
    public static BlockPos nearest(MapGenStructure structure, World world, BlockPos origin, boolean findUnexplored, boolean onlyGenerated, int maxRing) {
        ((MapGenBaseAccessor) structure).retrolocater$setWorld(world);
        ((MapGenStructureAccessor) structure).retrolocater$initializeStructureData(world);

        if (onlyGenerated) {
            return nearestGenerated(structure, world, origin);
        }
        if (structure.getClass() == MapGenStronghold.class) {
            return nearestStronghold((MapGenStronghold) structure, world, origin, findUnexplored, false);
        }
        if (structure instanceof MapGenVillage && decidesAsMapGenBase(structure.getClass())) {
            MapGenVillageAccessor village = (MapGenVillageAccessor) structure;
            return nearestByGrid(structure, world, origin, village.retrolocater$getDistance(), village.retrolocater$getMinDistance(),
                    10387312, findUnexplored, false, Math.max(100, maxRing / Math.max(1, village.retrolocater$getDistance()) + 2));
        }
        if (structure.getClass() == MapGenScatteredFeature.class) {
            MapGenScatteredFeatureAccessor temple = (MapGenScatteredFeatureAccessor) structure;
            return nearestByGrid(structure, world, origin, temple.retrolocater$getMaxDistance(), temple.retrolocater$getMinDistance(),
                    14357617, findUnexplored, false, Math.max(100, maxRing / Math.max(1, temple.retrolocater$getMaxDistance()) + 2));
        }
        if (structure.getClass() == MapGenNetherBridge.class) {
            return nearestNetherFortress(structure, world, origin, findUnexplored, false, Math.max(64, maxRing / 16 + 2));
        }
        return nearestByChunkRings(structure, world, origin, findUnexplored, false, maxRing);
    }

    @Nullable
    private static BlockPos nearestGenerated(MapGenStructure structure, World world, BlockPos origin) {
        Map structureMap = ((MapGenStructureAccessor) structure).retrolocater$getStructureMap();
        if (structureMap == null || structureMap.isEmpty()) {
            return null;
        }
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        for (Object value : structureMap.values()) {
            if (!(value instanceof StructureStart)) {
                continue;
            }
            StructureStart start = (StructureStart) value;
            if (!start.isSizeableStructure()) {
                continue;
            }
            int chunkX = start.func_143019_e();
            int chunkZ = start.func_143018_f();
            if (!ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)) {
                continue;
            }
            BlockPos middle = new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8);
            if (SearchPolicy.isExcluded(middle)) {
                continue;
            }
            long dx = (long) middle.getX() - origin.getX();
            long dz = (long) middle.getZ() - origin.getZ();
            long distSq = dx * dx + dz * dz;
            if (distSq < bestDistance) {
                bestDistance = distSq;
                best = middle;
            }
        }
        return best;
    }

    @Nullable
    private static BlockPos nearestStronghold(MapGenStronghold stronghold, World world, BlockPos origin, boolean findUnexplored, boolean onlyGenerated) {
        MapGenStructureAccessor accessor = (MapGenStructureAccessor) stronghold;
        synchronized (stronghold) {
            // Triggers MapGenStronghold's lazy structureCoords initialization if not yet computed
            accessor.retrolocater$canSpawnStructureAtCoords(0, 0);
        }
        List coords = accessor.retrolocater$getCoordList();
        if (coords == null) {
            return null;
        }
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        for (Object item : coords) {
            if (!(item instanceof ChunkPosition)) {
                continue;
            }
            BlockPos pos = BlockPos.from((ChunkPosition) item);
            int chunkX = pos.getX() >> 4;
            int chunkZ = pos.getZ() >> 4;
            if (findUnexplored && ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)
                    || onlyGenerated && !ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)
                    || SearchPolicy.isExcluded(pos)) {
                continue;
            }
            long dx = (long) pos.getX() - origin.getX();
            long dz = (long) pos.getZ() - origin.getZ();
            long distSq = dx * dx + dz * dz;
            if (distSq < bestDistance) {
                bestDistance = distSq;
                best = pos;
            }
        }
        return best;
    }

    @Nullable
    private static BlockPos nearestByGrid(MapGenStructure structure, World world, BlockPos origin, int spacing, int minDistance,
                                          int salt, boolean findUnexplored, boolean onlyGenerated, int maxCellRing) {
        if (spacing <= minDistance || spacing <= 0) {
            return nearestByChunkRings(structure, world, origin, findUnexplored, onlyGenerated, 256);
        }
        int originChunkX = origin.getX() >> 4;
        int originChunkZ = origin.getZ() >> 4;
        int originCellX = floorDiv(originChunkX, spacing);
        int originCellZ = floorDiv(originChunkZ, spacing);
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        int range = spacing - minDistance;
        for (int ring = 0; ring <= maxCellRing; ring++) {
            long minRingBlocks = Math.max(0L, (long) (ring - 1) * spacing * 16L);
            if (minRingBlocks * minRingBlocks > bestDistance) {
                break;
            }
            for (int dx = -ring; dx <= ring; dx++) {
                boolean onX = dx == -ring || dx == ring;
                for (int dz = -ring; dz <= ring; dz++) {
                    if (!onX && dz != -ring && dz != ring) {
                        continue;
                    }
                    int cellX = originCellX + dx;
                    int cellZ = originCellZ + dz;
                    Random cellRand = world.setRandomSeed(cellX, cellZ, salt);
                    int chunkX = cellX * spacing + cellRand.nextInt(range);
                    int chunkZ = cellZ * spacing + cellRand.nextInt(range);
                    if (findUnexplored && ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)
                            || onlyGenerated && !ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)
                            || !startsIn(structure, world, chunkX, chunkZ, true)) {
                        continue;
                    }
                    BlockPos middle = new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8);
                    if (SearchPolicy.isExcluded(middle)) {
                        continue;
                    }
                    long bx = (long) middle.getX() - origin.getX();
                    long bz = (long) middle.getZ() - origin.getZ();
                    long distSq = bx * bx + bz * bz;
                    if (distSq < bestDistance) {
                        bestDistance = distSq;
                        best = middle;
                    }
                }
            }
        }
        return best;
    }

    @Nullable
    private static BlockPos nearestNetherFortress(MapGenStructure structure, World world, BlockPos origin, boolean findUnexplored, boolean onlyGenerated, int maxRegionRing) {
        int originRegionX = (origin.getX() >> 4) >> 4;
        int originRegionZ = (origin.getZ() >> 4) >> 4;
        long seed = world.getSeed();
        Random rand = new Random();
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        for (int ring = 0; ring <= maxRegionRing; ring++) {
            long minRingBlocks = Math.max(0L, (long) (ring - 1) * 256L);
            if (minRingBlocks * minRingBlocks > bestDistance) {
                break;
            }
            for (int dx = -ring; dx <= ring; dx++) {
                boolean onX = dx == -ring || dx == ring;
                for (int dz = -ring; dz <= ring; dz++) {
                    if (!onX && dz != -ring && dz != ring) {
                        continue;
                    }
                    int rx = originRegionX + dx;
                    int rz = originRegionZ + dz;
                    rand.setSeed((long) (rx ^ (rz << 4)) ^ seed);
                    rand.nextInt();
                    if (rand.nextInt(3) != 0) {
                        continue;
                    }
                    int chunkX = (rx << 4) + 4 + rand.nextInt(8);
                    int chunkZ = (rz << 4) + 4 + rand.nextInt(8);
                    if (findUnexplored && ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)
                            || onlyGenerated && !ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)) {
                        continue;
                    }
                    BlockPos middle = new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8);
                    if (SearchPolicy.isExcluded(middle)) {
                        continue;
                    }
                    long bx = (long) middle.getX() - origin.getX();
                    long bz = (long) middle.getZ() - origin.getZ();
                    long distSq = bx * bx + bz * bz;
                    if (distSq < bestDistance) {
                        bestDistance = distSq;
                        best = middle;
                    }
                }
            }
        }
        return best;
    }

    @Nullable
    private static BlockPos nearestByChunkRings(MapGenStructure structure, World world, BlockPos origin, boolean findUnexplored, boolean onlyGenerated, int maxRing) {
        int originChunkX = origin.getX() >> 4;
        int originChunkZ = origin.getZ() >> 4;
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        for (int ring = 0; ring <= maxRing; ring++) {
            long ringDistance = Math.max(0, ring * 16L - 8);
            if (ringDistance * ringDistance > bestDistance) {
                break;
            }
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    int chunkX = originChunkX + dx;
                    int chunkZ = originChunkZ + dz;
                    if (findUnexplored && ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)
                            || onlyGenerated && !ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)
                            || !startsIn(structure, world, chunkX, chunkZ, true)) {
                        continue;
                    }
                    BlockPos middle = new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8);
                    if (SearchPolicy.isExcluded(middle)) {
                        continue;
                    }
                    long x = (long) middle.getX() - origin.getX();
                    long z = (long) middle.getZ() - origin.getZ();
                    if (x * x + z * z < bestDistance) {
                        bestDistance = x * x + z * z;
                        best = middle;
                    }
                }
            }
        }
        return best;
    }

    public static boolean startsIn(MapGenStructure structure, World world, int chunkX, int chunkZ, boolean useExisting) {
        long key = ChunkCoordIntPair.chunkXZ2Int(chunkX, chunkZ);
        if (useExisting) {
            Object existingObj = ((MapGenStructureAccessor) structure).retrolocater$getStructureMap().get(key);
            if (existingObj instanceof StructureStart && ((StructureStart) existingObj).isSizeableStructure()) {
                return true;
            }
        }
        ChunkCache<Boolean> known;
        synchronized (STARTS) {
            known = STARTS.computeIfAbsent(structure, s -> new ChunkCache<>(Boolean.FALSE, CACHED_REGIONS));
        }
        Boolean cached = known.get(chunkX, chunkZ);
        if (cached != null) {
            return cached;
        }
        boolean starts;
        synchronized (structure) {
            Random random = ((MapGenBaseAccessor) structure).retrolocater$getRand();
            long seed = world.getSeed();
            random.setSeed(seed);
            long xFactor = random.nextLong();
            long zFactor = random.nextLong();
            random.setSeed((long) chunkX * xFactor ^ (long) chunkZ * zFactor ^ seed);
            random.nextInt();
            MapGenStructureAccessor accessor = (MapGenStructureAccessor) structure;
            starts = accessor.retrolocater$canSpawnStructureAtCoords(chunkX, chunkZ)
                    && accessor.retrolocater$getStructureStart(chunkX, chunkZ).isSizeableStructure();
        }
        known.put(chunkX, chunkZ, starts);
        return starts;
    }

    private static int floorDiv(int a, int b) {
        int r = a / b;
        if ((a ^ b) < 0 && (r * b != a)) {
            r--;
        }
        return r;
    }

}
