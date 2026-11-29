package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.mixin.MapGenBaseAccessor;
import com.cosmos.retrolocater.mixin.MapGenStructureAccessor;
import com.cosmos.retrolocater.util.ChunkCache;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.MapGenBase;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.StructureStart;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds structures the way they really generate. Whether a MapGenStructure starts a structure in a chunk is
 * decided in MapGenStructure#recursiveGenerate (final): with the generator's random seeded as MapGenBase#generate
 * seeds it for that chunk, canSpawnStructureAtCoords, then the start's isSizeableStructure. None of it depends on
 * terrain, so replaying it gives exactly where structures go, unexplored areas included.
 * <p>
 * Mods implement getNearestStructurePos themselves and some get it wrong: the Aether's dungeons roll an unseeded
 * random (a different answer every time), AbyssalCraft's Dreadlands mineshafts and Omothol answer nothing, and even
 * vanilla's mineshafts seed with the wrong formula (x ^ z instead of MapGenBase's). Generators that override
 * MapGenBase#generate decide some other way and aren't replayed.
 */
public final class MapGenReplay {

    private static final Map<Class<?>, Boolean> REPLAYABLE = new ConcurrentHashMap<>();
    /**
     * Whether a structure starts in a chunk, by generator and chunk; the answer never changes within a world. At
     * most this many regions of 32 by 32 chunks per generator, the least recently used ones dropped.
     */
    private static final int CACHED_REGIONS = 4096;
    private static final Map<MapGenStructure, ChunkCache<Boolean>> STARTS = new WeakHashMap<>();

    private MapGenReplay() {
    }

    /**
     * Whether the generator decides as MapGenBase#generate drives it, i.e. it doesn't override generate
     */
    public static boolean canReplay(MapGenStructure structure) {
        return REPLAYABLE.computeIfAbsent(structure.getClass(), MapGenReplay::decidesAsMapGenBase);
    }

    private static boolean decidesAsMapGenBase(Class<?> clazz) {
        for (Class<?> c = clazz; c != MapGenStructure.class && c != null; c = c.getSuperclass()) {
            for (Method method : c.getDeclaredMethods()) {
                if (("generate".equals(method.getName()) || "func_186125_a".equals(method.getName()))
                        && Arrays.equals(method.getParameterTypes(), new Class<?>[]{World.class, int.class, int.class, ChunkPrimer.class})) {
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

    /**
     * The nearest chunk a structure starts in, as a block in its middle like vanilla's /locate answers, searching
     * square rings of chunks outwards up to a radius in chunks
     *
     * @param onlyGenerated only structures starting in chunks that already generated
     */
    @Nullable
    public static BlockPos nearest(MapGenStructure structure, World world, BlockPos origin, boolean findUnexplored, boolean onlyGenerated, int maxRing) {
        ((MapGenBaseAccessor) structure).retrolocater$setWorld(world);
        ((MapGenStructureAccessor) structure).retrolocater$initializeStructureData(world);
        int originChunkX = origin.getX() >> 4;
        int originChunkZ = origin.getZ() >> 4;
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        for (int ring = 0; ring <= maxRing; ring++) {
            // Every chunk middle on this ring is at least this far away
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
                    if (findUnexplored && world.isChunkGeneratedAt(chunkX, chunkZ) || !startsIn(structure, world, chunkX, chunkZ, true)
                            || onlyGenerated && !world.isChunkGeneratedAt(chunkX, chunkZ)) {
                        continue;
                    }
                    BlockPos middle = new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8);
                    if (SearchPolicy.isExcluded(middle)) {
                        continue;
                    }
                    long x = middle.getX() - origin.getX();
                    long z = middle.getZ() - origin.getZ();
                    if (x * x + z * z < bestDistance) {
                        bestDistance = x * x + z * z;
                        best = middle;
                    }
                }
            }
        }
        return best;
    }

    /**
     * Whether a structure starts in the chunk: the start already made there, or recursiveGenerate's decision
     *
     * @param useExisting false to replay even where a start exists, for checking the replay against them
     */
    public static boolean startsIn(MapGenStructure structure, World world, int chunkX, int chunkZ, boolean useExisting) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        if (useExisting) {
            StructureStart existing = ((MapGenStructureAccessor) structure).retrolocater$getStructureMap().get(key);
            // A start loaded from the save may not know it is sizeable (Atum keeps that in a field it doesn't save):
            // then the replay decides, as for a start made in this session
            if (existing != null && existing.isSizeableStructure()) {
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
        // Generation holds the same lock while it uses the random
        synchronized (structure) {
            Random random = ((MapGenBaseAccessor) structure).retrolocater$getRand();
            long seed = world.getSeed();
            random.setSeed(seed);
            long xFactor = random.nextLong();
            long zFactor = random.nextLong();
            random.setSeed(chunkX * xFactor ^ chunkZ * zFactor ^ seed);
            random.nextInt();
            MapGenStructureAccessor accessor = (MapGenStructureAccessor) structure;
            starts = accessor.retrolocater$canSpawnStructureAtCoords(chunkX, chunkZ) && accessor.retrolocater$getStructureStart(chunkX, chunkZ).isSizeableStructure();
        }
        known.put(chunkX, chunkZ, starts);
        return starts;
    }

    /**
     * Not vanilla's own: vanilla's structures answer /locate correctly except mineshafts, which are replayed
     * through MixinMapGenMineshaft
     */
    public static boolean isModded(MapGenBase structure) {
        return !structure.getClass().getName().startsWith("net.minecraft.");
    }

}
