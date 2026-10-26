package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.PredictionStatus;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.record.StructureRecordData;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Structures whose positions are predicted chunk by chunk. Each one is registered as a Retro Locater locator
 * under the same id its recorded instances have, so /locate takes whichever is nearer: a predicted one (also in
 * unexplored chunks) or a recorded one.
 */
public final class Predictions {

    /**
     * Cached answers per structure and dimension; the answer for a chunk never changes within a world
     */
    private static final int CACHE_SIZE = 1 << 20;
    /**
     * A prediction and a recorded instance this close (in blocks) are the same structure
     */
    public static final int MATCH_DISTANCE = 32;

    private static final Map<String, ChunkPredictor> PREDICTORS = new LinkedHashMap<>();
    private static final Map<String, Map<Long, Prediction>> CACHE = new HashMap<>();

    private Predictions() {
    }

    public static synchronized void register(String id, ChunkPredictor predictor) {
        PREDICTORS.put(id, predictor);
        RetroLocaterAPI.registerLocator(id, (world, origin, findUnexplored) -> locate(id, world, origin));
    }

    @Nullable
    public static synchronized ChunkPredictor get(String id) {
        return PREDICTORS.get(id);
    }

    public static synchronized void clearCaches() {
        CACHE.clear();
    }

    /**
     * The prediction for one chunk, cached
     */
    public static Prediction predict(String id, WorldServer world, int chunkX, int chunkZ) {
        ChunkPredictor predictor = get(id);
        if (predictor == null) {
            return Prediction.NONE;
        }
        Map<Long, Prediction> cache;
        synchronized (Predictions.class) {
            cache = CACHE.computeIfAbsent(id + "@" + world.provider.getDimension(), k -> lruMap());
        }
        long key = ChunkPos.asLong(chunkX, chunkZ);
        Prediction prediction = cache.get(key);
        if (prediction == null) {
            prediction = predictor.predict(world, chunkX, chunkZ);
            cache.put(key, prediction);
        }
        return prediction;
    }

    /**
     * Nearest predicted instance, searching square rings of chunks outwards until no closer one is possible
     */
    @Nullable
    private static BlockPos locate(String id, WorldServer world, BlockPos origin) {
        long start = System.nanoTime();
        StructureRecordData records = StructureRecordData.get(world);
        List<BlockPos> recorded = records.centersOf(id);
        int originChunkX = origin.getX() >> 4;
        int originChunkZ = origin.getZ() >> 4;
        int maxRing = RetroLocaterConfig.compat.predictionSearchRadius / 16;
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        int chunks = 0;
        for (int ring = 0; ring <= maxRing; ring++) {
            // Every chunk in this ring is at least this far away
            long ringDistance = Math.max(0, (ring - 1) * 16L);
            if (ringDistance * ringDistance > bestDistance) {
                break;
            }
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    chunks++;
                    BlockPos position = predict(id, world, originChunkX + dx, originChunkZ + dz).getPosition();
                    if (position != null && !isContradicted(records, recorded, position)) {
                        long x = position.getX() - origin.getX();
                        long z = position.getZ() - origin.getZ();
                        if (x * x + z * z < bestDistance) {
                            bestDistance = x * x + z * z;
                            best = position;
                        }
                    }
                }
            }
        }
        RetroLocater.LOGGER.debug("Predicting {} checked {} chunks in {} ms", id, chunks, (System.nanoTime() - start) / 1_000_000);
        return best;
    }

    /**
     * Whether a located position is one of the seed-based predictions of a structure the query names, and how
     * sure that prediction is now.
     */
    public static PredictionStatus status(WorldServer world, String query, BlockPos position) {
        StructureQuery parsed = StructureQuery.parse(query);
        List<String> ids;
        synchronized (Predictions.class) {
            ids = new ArrayList<>(PREDICTORS.keySet());
        }
        StructureRecordData records = StructureRecordData.get(world);
        for (String id : ids) {
            if (!parsed.matches(id)) {
                continue;
            }
            BlockPos predicted = predict(id, world, position.getX() >> 4, position.getZ() >> 4).getPosition();
            if (predicted == null || predicted.getX() != position.getX() || predicted.getZ() != position.getZ()) {
                continue;
            }
            List<BlockPos> recorded = records.centersOf(id);
            if (isConfirmed(recorded, position)) {
                return PredictionStatus.CONFIRMED;
            }
            return isContradicted(records, recorded, position) ? PredictionStatus.CONTRADICTED : PredictionStatus.UNCONFIRMED;
        }
        return PredictionStatus.NOT_PREDICTED;
    }

    private static boolean isConfirmed(List<BlockPos> recorded, BlockPos position) {
        for (BlockPos instance : recorded) {
            if (Math.abs(instance.getX() - position.getX()) <= MATCH_DISTANCE && Math.abs(instance.getZ() - position.getZ()) <= MATCH_DISTANCE) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether Retro Locater watched the predicted chunk generate and nothing was recorded there: the mod decided
     * against it after all (its own spacing rules, a deferred structure that never got built...).
     */
    public static boolean isContradicted(StructureRecordData records, List<BlockPos> recorded, BlockPos position) {
        return records.isWatched(position.getX() >> 4, position.getZ() >> 4) && !isConfirmed(recorded, position);
    }

    private static Map<Long, Prediction> lruMap() {
        return Collections.synchronizedMap(new LinkedHashMap<Long, Prediction>(16, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, Prediction> eldest) {
                return size() > CACHE_SIZE;
            }
        });
    }

    static void warnUnsupported(String mod, Throwable e) {
        RetroLocater.LOGGER.warn("Unsupported {} version, its structures can only be found where they already generated", mod, e);
    }

}
