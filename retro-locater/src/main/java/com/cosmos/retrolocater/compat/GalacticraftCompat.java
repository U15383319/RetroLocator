package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.IStructureLocator;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.compat.prediction.ReplayRandom;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.util.ChunkStatus;
import cpw.mods.fml.common.Loader;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.IChunkProvider;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Galacticraft (1.7.10, both classic 3.0.12.x and GTNH 3.4.x):
 * Exact O(rings^2) locator for micdoodle8.mods.galacticraft.core.world.gen.dungeon.MapGenDungeon
 * (Moon T1 boss dungeons, Mars T2 boss dungeons, and addon planets whose IChunkProvider holds a MapGenDungeon).
 * Note: MapGenVillageMoon extends vanilla MapGenStructure and is already handled automatically by MapGenReplay.
 */
public final class GalacticraftCompat {

    private static final String MOD_ID = "GalacticraftCore";
    public static final String DUNGEON_ID = "GalacticraftCore:dungeon";

    private static final int SPACING = 44;
    private static final long X_MULT = 341873128712L;
    private static final long Z_MULT = 132897987541L;
    private static final long SALT = 4291754L;

    private static final Map<Class<?>, Boolean> PROVIDER_HAS_DUNGEON = new ConcurrentHashMap<>();

    private GalacticraftCompat() {
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.galacticraft || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            Class<?> mapGenDungeonClass = Class.forName("micdoodle8.mods.galacticraft.core.world.gen.dungeon.MapGenDungeon");
            RetroLocaterAPI.registerLocator(DUNGEON_ID, new IStructureLocator() {
                @Override
                public boolean canGenerateIn(WorldServer world) {
                    return hasDungeonGenerator(world, mapGenDungeonClass);
                }

                @Nullable
                @Override
                public BlockPos locate(WorldServer world, BlockPos origin, boolean findUnexplored) {
                    if (!canGenerateIn(world)) {
                        return null;
                    }
                    boolean onlyGenerated = SearchPolicy.exactOnlyGenerated();
                    int originCellX = Math.floorDiv(origin.getX() >> 4, SPACING);
                    int originCellZ = Math.floorDiv(origin.getZ() >> 4, SPACING);
                    int maxRing = Math.max(12, RetroLocaterConfig.compat.predictionSearchRadius / (SPACING * 16) + 2);
                    long worldSeed = world.getSeed();
                    int dimId = world.provider.dimensionId;
                    BlockPos best = null;
                    long bestDistSq = Long.MAX_VALUE;
                    for (int ring = 0; ring <= maxRing; ring++) {
                        long minRingBlocks = Math.max(0L, (long) (ring - 1) * SPACING * 16L);
                        if (minRingBlocks * minRingBlocks > bestDistSq) {
                            break;
                        }
                        for (int dx = -ring; dx <= ring; dx++) {
                            boolean onX = dx == -ring || dx == ring;
                            for (int dz = -ring; dz <= ring; dz++) {
                                if (!onX && dz != -ring && dz != ring) {
                                    continue;
                                }
                                BlockPos pos = dungeonInCell(worldSeed, dimId, originCellX + dx, originCellZ + dz);
                                int chunkX = pos.getX() >> 4;
                                int chunkZ = pos.getZ() >> 4;
                                if (findUnexplored && ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)
                                        || onlyGenerated && !ChunkStatus.isChunkGenerated(world, chunkX, chunkZ)
                                        || SearchPolicy.isExcluded(pos)) {
                                    continue;
                                }
                                long bx = (long) pos.getX() - origin.getX();
                                long bz = (long) pos.getZ() - origin.getZ();
                                long distSq = bx * bx + bz * bz;
                                if (distSq < bestDistSq) {
                                    bestDistSq = distSq;
                                    best = pos;
                                }
                            }
                        }
                    }
                    return best;
                }
            });
            RetroLocater.LOGGER.info("Galacticraft Moon/Mars dungeons can be located from seed");
        } catch (ReflectiveOperationException | LinkageError e) {
            RetroLocater.LOGGER.debug("Galacticraft MapGenDungeon compat skipped", e);
        }
    }

    /**
     * Exact deterministic replay of MapGenDungeon#canGenDungeonAtCoords(long, int, int) for cell (cellX, cellZ).
     */
    public static BlockPos dungeonInCell(long worldSeed, int dimId, int cellX, int cellZ) {
        long seed = cellX * X_MULT + cellZ * Z_MULT + worldSeed + SALT + dimId;
        Random rand = new ReplayRandom(seed);
        int chunkX = cellX * SPACING + rand.nextInt(SPACING);
        int chunkZ = cellZ * SPACING + rand.nextInt(SPACING);
        return new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8);
    }

    /**
     * Exact cell-membership check mirroring MapGenDungeon#canGenDungeonAtCoords(long, int, int).
     */
    public static boolean isDungeonChunk(long worldSeed, int dimId, int chunkX, int chunkZ) {
        int cellX = Math.floorDiv(chunkX, SPACING);
        int cellZ = Math.floorDiv(chunkZ, SPACING);
        BlockPos pos = dungeonInCell(worldSeed, dimId, cellX, cellZ);
        return (pos.getX() >> 4) == chunkX && (pos.getZ() >> 4) == chunkZ;
    }

    private static boolean hasDungeonGenerator(WorldServer world, Class<?> mapGenDungeonClass) {
        if (world.theChunkProviderServer == null) {
            return false;
        }
        IChunkProvider provider = world.theChunkProviderServer.currentChunkProvider;
        if (provider == null) {
            return false;
        }
        return PROVIDER_HAS_DUNGEON.computeIfAbsent(provider.getClass(), clazz -> {
            for (Class<?> c = clazz; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (mapGenDungeonClass.isAssignableFrom(field.getType())) {
                        return true;
                    }
                }
            }
            return false;
        });
    }

}
