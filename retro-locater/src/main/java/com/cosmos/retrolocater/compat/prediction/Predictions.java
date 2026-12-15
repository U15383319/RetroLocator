package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.IStructureLocator;
import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.PredictionStatus;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.record.StructureRecordData;
import com.cosmos.retrolocater.record.WorldGenCapture;
import com.cosmos.retrolocater.util.ChunkCache;
import com.cosmos.retrolocater.util.ChunkStatus;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.biome.WorldChunkManagerHell;
import net.minecraft.world.gen.layer.IntCache;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Registry and search engine for seed-based 1.7.10 chunk predictors.
 */
public final class Predictions {

    private static final int CACHED_REGIONS = 4096;
    public static final int MATCH_DISTANCE = 32;

    private static final Map<String, Registration> PREDICTORS = new LinkedHashMap<>();
    private static final Map<String, ChunkCache<Prediction>> CACHE = new HashMap<>();
    private static final List<Runnable> CACHE_CLEARERS = new ArrayList<>();

    private Predictions() {
    }

    public static Builder define(String id) {
        return new Builder(id);
    }

    private static synchronized void register(String id, Registration registration) {
        WorldGenCapture.markKnownStructure(registration.recordedId);
        if (RetroLocaterConfig.isPredictionDisabled(id)) {
            return;
        }
        PREDICTORS.put(id, registration);
        RetroLocaterAPI.registerLocator(id, new IStructureLocator() {
            @Override
            public BlockPos locate(WorldServer world, BlockPos origin, boolean findUnexplored) {
                return SearchPolicy.forTier(registration.reliability.getReliability()) == SearchMode.GENERATED
                        ? null
                        : Predictions.locate(id, world, origin);
            }

            @Override
            public boolean canGenerateIn(WorldServer world) {
                return registration.possibleIn.test(world);
            }
        });
    }

    @Nullable
    public static synchronized Registration get(String id) {
        return PREDICTORS.get(id);
    }

    public static Set<Reliability> tiersLeftOut(WorldServer world, String query, SearchMode mode) {
        StructureQuery parsed = StructureQuery.parse(query);
        Set<Reliability> tiers = EnumSet.noneOf(Reliability.class);
        Map<String, Registration> registrations;
        synchronized (Predictions.class) {
            registrations = new LinkedHashMap<>(PREDICTORS);
        }
        for (Map.Entry<String, Registration> entry : registrations.entrySet()) {
            Reliability tier = entry.getValue().reliability.getReliability();
            if (parsed.matches(entry.getKey()) && entry.getValue().possibleIn.test(world)
                    && SearchPolicy.forTier(mode, tier) == SearchMode.GENERATED) {
                tiers.add(tier);
            }
        }
        return tiers;
    }

    @Nullable
    public static PredictionReliability reliability(String id) {
        Registration registration = get(id);
        return registration == null ? null : registration.reliability;
    }

    public static int exclusionRadius(String query) {
        int radius = MATCH_DISTANCE;
        if (query == null || query.trim().isEmpty()) {
            return radius;
        }
        StructureQuery parsed = StructureQuery.parse(query);
        Map<String, Registration> registrations;
        synchronized (Predictions.class) {
            registrations = new LinkedHashMap<>(PREDICTORS);
        }
        for (Map.Entry<String, Registration> entry : registrations.entrySet()) {
            if (parsed.matches(entry.getKey())) {
                radius = Math.max(radius, entry.getValue().matchDistance);
            }
        }
        return radius;
    }

    public static synchronized void clearCaches() {
        CACHE.clear();
        CACHE_CLEARERS.forEach(Runnable::run);
    }

    static synchronized void onClearCaches(Runnable clear) {
        CACHE_CLEARERS.add(clear);
    }

    public static Prediction predict(String id, WorldServer world, int chunkX, int chunkZ) {
        Registration registration = get(id);
        if (registration == null) {
            return Prediction.NONE;
        }
        ChunkCache<Prediction> cache;
        synchronized (Predictions.class) {
            cache = CACHE.computeIfAbsent(id + "@" + world.provider.dimensionId, k -> new ChunkCache<>(Prediction.NONE, CACHED_REGIONS));
        }
        Prediction prediction = cache.get(chunkX, chunkZ);
        if (prediction == null) {
            prediction = registration.predictor.predict(world, chunkX, chunkZ).inChunk(chunkX, chunkZ);
            cache.put(chunkX, chunkZ, prediction);
        }
        return prediction;
    }

    /**
     * Exact biome at (x, z) without generating chunks.
     */
    public static BiomeGenBase biomeAt(WorldServer world, int x, int z) {
        if (ChunkStatus.isChunkLoaded(world, x >> 4, z >> 4)) {
            return world.getBiomeGenForCoords(x, z);
        }
        IntCache.resetIntCache();
        BiomeGenBase[] result = world.getWorldChunkManager().getBiomeGenAt(null, x, z, 1, 1, false);
        IntCache.resetIntCache();
        return result != null && result.length > 0 && result[0] != null ? result[0] : BiomeGenBase.plains;
    }

    static boolean mayHaveBiome(WorldServer world, Predicate<BiomeGenBase> test) {
        WorldChunkManager manager = world.getWorldChunkManager();
        if (manager instanceof WorldChunkManagerHell) {
            BiomeGenBase single = manager.getBiomeGenAt(0, 0);
            return single != null && test.test(single);
        }
        return true;
    }

    @Nullable
    private static BlockPos locate(String id, WorldServer world, BlockPos origin) {
        Registration registration = get(id);
        if (registration == null) {
            return null;
        }
        long start = System.nanoTime();
        StructureRecordData records = StructureRecordData.get(world);
        boolean recordedHere = registration.recordedId.equals(id);
        int originChunkX = origin.getX() >> 4;
        int originChunkZ = origin.getZ() >> 4;
        int maxRing = RetroLocaterConfig.compat.predictionSearchRadius / 16;
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        int chunks = 0;
        for (int ring = 0; ring <= maxRing; ring++) {
            long ringDistance = Math.max(0, (ring - 1) * 16L - registration.reach);
            if (ringDistance * ringDistance > bestDistance) {
                break;
            }
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    chunks++;
                    Prediction prediction = predict(id, world, originChunkX + dx, originChunkZ + dz);
                    BlockPos position = prediction.getPosition();
                    if (position == null || SearchPolicy.isExcluded(position) || isContradicted(world, registration, records, prediction)
                            || recordedHere && isConfirmed(world, registration, records, prediction.getAnchor())) {
                        continue;
                    }
                    long x = (long) position.getX() - origin.getX();
                    long z = (long) position.getZ() - origin.getZ();
                    if (x * x + z * z < bestDistance) {
                        bestDistance = x * x + z * z;
                        best = position;
                    }
                }
            }
        }
        RetroLocater.LOGGER.debug("Predicting {} checked {} chunks in {} ms", id, chunks, (System.nanoTime() - start) / 1_000_000);
        return best;
    }

    public static PredictionStatus status(WorldServer world, String query, BlockPos position) {
        Match match = find(world, query, position);
        return match == null ? PredictionStatus.NOT_PREDICTED : status(world, match.registration, match.prediction);
    }

    @Nullable
    public static PredictionReliability reliabilityAt(WorldServer world, String query, BlockPos position) {
        Match match = find(world, query, position);
        return match == null ? null : match.registration.reliability;
    }

    private static PredictionStatus status(WorldServer world, Registration registration, Prediction prediction) {
        StructureRecordData records = StructureRecordData.get(world);
        if (isConfirmed(world, registration, records, prediction.getAnchor())) {
            return PredictionStatus.CONFIRMED;
        }
        return isContradicted(world, registration, records, prediction) ? PredictionStatus.CONTRADICTED : PredictionStatus.UNCONFIRMED;
    }

    @Nullable
    public static List<ChunkCoordIntPair> chunksToSettle(WorldServer world, String query, BlockPos position) {
        Match match = find(world, query, position);
        if (match == null) {
            return null;
        }
        int anchorX = match.prediction.getChunk().chunkXPos;
        int anchorZ = match.prediction.getChunk().chunkZPos;
        List<ChunkCoordIntPair> last = new ArrayList<>();
        for (int[] offset : new int[][]{{0, 0}, {1, 0}, {0, 1}, {1, 1}}) {
            last.add(new ChunkCoordIntPair(anchorX + offset[0], anchorZ + offset[1]));
        }
        List<ChunkCoordIntPair> chunks = new ArrayList<>();
        BlockPos predictedPos = match.prediction.getPosition();
        if (predictedPos != null) {
            int posX = predictedPos.getX() >> 4;
            int posZ = predictedPos.getZ() >> 4;
            if (posX != anchorX || posZ != anchorZ) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        ChunkCoordIntPair chunk = new ChunkCoordIntPair(posX + dx, posZ + dz);
                        if (!last.contains(chunk) && !chunks.contains(chunk)) {
                            chunks.add(chunk);
                        }
                    }
                }
            }
        }
        int radius = match.registration.settleRadius;
        for (int dx = -radius; dx <= radius + 1; dx++) {
            for (int dz = -radius; dz <= radius + 1; dz++) {
                ChunkCoordIntPair chunk = new ChunkCoordIntPair(anchorX + dx, anchorZ + dz);
                if (radius > 0 && !last.contains(chunk) && !chunks.contains(chunk) && dx <= radius && dz <= radius) {
                    chunks.add(chunk);
                }
            }
        }
        chunks.addAll(last);
        return chunks;
    }

    @Nullable
    private static Match find(WorldServer world, String query, BlockPos position) {
        StructureQuery parsed = StructureQuery.parse(query);
        Map<String, Registration> registrations;
        synchronized (Predictions.class) {
            registrations = new LinkedHashMap<>(PREDICTORS);
        }
        for (Map.Entry<String, Registration> entry : registrations.entrySet()) {
            if (parsed.matches(entry.getKey())) {
                Prediction prediction = findPredictionAt(entry.getKey(), entry.getValue(), world, position);
                if (prediction != null) {
                    return new Match(entry.getValue(), prediction);
                }
            }
        }
        return null;
    }

    public static List<Listed> nearest(String id, WorldServer world, BlockPos origin, int count, int radius) {
        List<Listed> found = new ArrayList<>();
        Registration registration = get(id);
        if (registration == null) {
            return found;
        }
        int originChunkX = origin.getX() >> 4;
        int originChunkZ = origin.getZ() >> 4;
        for (int ring = 0; ring <= radius / 16; ring++) {
            if (found.size() >= count) {
                long ringDistance = Math.max(0, (ring - 1) * 16L - registration.reach);
                if (ringDistance * ringDistance > found.get(count - 1).distanceSq) {
                    break;
                }
            }
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    Prediction prediction = predict(id, world, originChunkX + dx, originChunkZ + dz);
                    if (prediction.getPosition() != null) {
                        found.add(new Listed(prediction.getPosition(), status(world, registration, prediction), origin));
                    }
                }
            }
            found.sort(Comparator.comparingLong(listed -> listed.distanceSq));
        }
        return found.size() > count ? new ArrayList<>(found.subList(0, count)) : found;
    }

    @Nullable
    private static Prediction findPredictionAt(String id, Registration registration, WorldServer world, BlockPos position) {
        int chunkReach = (registration.reach + 31) >> 4;
        for (int dx = -chunkReach; dx <= chunkReach; dx++) {
            for (int dz = -chunkReach; dz <= chunkReach; dz++) {
                Prediction prediction = predict(id, world, (position.getX() >> 4) + dx, (position.getZ() >> 4) + dz);
                BlockPos predicted = prediction.getPosition();
                if (predicted != null && predicted.getX() == position.getX() && predicted.getZ() == position.getZ()) {
                    return prediction;
                }
            }
        }
        return null;
    }

    public static boolean isConfirmed(Registration registration, StructureRecordData records, BlockPos anchor) {
        return records.hasRecordNear(registration.recordedId, anchor.getX(), anchor.getZ(), registration.matchDistance);
    }

    public static boolean isConfirmed(WorldServer world, Registration registration, StructureRecordData records, BlockPos anchor) {
        return isConfirmed(registration, records, anchor)
                || (registration.confirmedBy != null && registration.confirmedBy.test(world, anchor));
    }

    public static boolean isContradicted(Registration registration, StructureRecordData records, Prediction prediction) {
        return isSettled(registration, records, prediction) && !isConfirmed(registration, records, prediction.getAnchor());
    }

    public static boolean isContradicted(WorldServer world, Registration registration, StructureRecordData records, Prediction prediction) {
        return isSettled(registration, records, prediction) && !isConfirmed(world, registration, records, prediction.getAnchor());
    }

    public static boolean isSettled(Registration registration, StructureRecordData records, Prediction prediction) {
        ChunkCoordIntPair chunk = prediction.getChunk();
        int radius = registration.settleRadius;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (!records.isWatched(chunk.chunkXPos + dx, chunk.chunkZPos + dz)) {
                    return false;
                }
            }
        }
        return true;
    }

    static void warnUnsupported(String mod, Throwable e) {
        RetroLocater.LOGGER.warn("Unsupported {} version, its structures can only be found where they already generated", mod, e);
    }

    private static final class Match {
        final Registration registration;
        final Prediction prediction;

        Match(Registration registration, Prediction prediction) {
            this.registration = registration;
            this.prediction = prediction;
        }
    }

    public static final class Listed {
        private final BlockPos position;
        private final PredictionStatus status;
        private final long distanceSq;

        Listed(BlockPos position, PredictionStatus status, BlockPos origin) {
            this.position = position;
            this.status = status;
            long x = (long) position.getX() - origin.getX();
            long z = (long) position.getZ() - origin.getZ();
            distanceSq = x * x + z * z;
        }

        public BlockPos getPosition() {
            return position;
        }

        public PredictionStatus getStatus() {
            return status;
        }
    }

    public static final class Registration {
        private final String recordedId;
        private final int matchDistance;
        private final int reach;
        private final int settleRadius;
        private final Predicate<WorldServer> possibleIn;
        @Nullable
        private final BiPredicate<WorldServer, BlockPos> confirmedBy;
        private final PredictionReliability reliability;
        @Nullable
        private final String fingerprint;
        private final ChunkPredictor predictor;

        private Registration(Builder builder, ChunkPredictor predictor) {
            recordedId = builder.recordedId;
            matchDistance = builder.matchDistance;
            reach = builder.reach;
            settleRadius = builder.settleRadius;
            possibleIn = builder.possibleIn;
            confirmedBy = builder.confirmedBy;
            ModContainer mod = Loader.instance().getIndexedModList().get(builder.modId);
            fingerprint = builder.logic.length > 0 ? LogicFingerprint.of(builder.logic) : null;
            boolean sameLogic = fingerprint != null && (fingerprint.equals(builder.testedFingerprint) || builder.equivalentFingerprints.contains(fingerprint));
            reliability = new PredictionReliability(builder.reliability, builder.dependsOnExploration,
                    mod != null ? mod.getName() : builder.modId, builder.testedVersion,
                    mod != null ? mod.getVersion() : null, sameLogic);
            RetroLocater.LOGGER.debug("Logic fingerprint of {}: {} (tested {})", builder.id, fingerprint, builder.testedFingerprint);
            this.predictor = predictor;
        }

        public String getRecordedId() {
            return recordedId;
        }

        public int getMatchDistance() {
            return matchDistance;
        }

        @Nullable
        public String getFingerprint() {
            return fingerprint;
        }
    }

    public static final class Builder {
        private final String id;
        private String recordedId;
        private int matchDistance = MATCH_DISTANCE;
        private int reach;
        private int settleRadius;
        private Predicate<WorldServer> possibleIn = world -> true;
        @Nullable
        private BiPredicate<WorldServer, BlockPos> confirmedBy;
        private Reliability reliability = Reliability.UNKNOWN;
        private boolean dependsOnExploration;
        private String modId;
        @Nullable
        private String testedVersion;
        @Nullable
        private String testedFingerprint;
        private final Set<String> equivalentFingerprints = new HashSet<>();
        private String[] logic = new String[0];

        private Builder(String id) {
            this.id = id;
            recordedId = id;
            modId = id.substring(0, Math.max(0, id.indexOf(':')));
        }

        public Builder recordedAs(String recordedId) {
            this.recordedId = recordedId;
            return this;
        }

        public Builder matchDistance(int matchDistance) {
            this.matchDistance = matchDistance;
            return this;
        }

        public Builder reach(int reach) {
            this.reach = reach;
            return this;
        }

        public Builder settleRadius(int settleRadius) {
            this.settleRadius = settleRadius;
            return this;
        }

        public Builder possibleIn(Predicate<WorldServer> possibleIn) {
            this.possibleIn = possibleIn;
            return this;
        }

        public Builder confirmedBy(BiPredicate<WorldServer, BlockPos> confirmedBy) {
            this.confirmedBy = confirmedBy;
            return this;
        }

        public Builder reliability(Reliability reliability) {
            this.reliability = reliability;
            return this;
        }

        public Builder dependsOnExploration() {
            dependsOnExploration = true;
            return this;
        }

        public Builder testedWith(String modId, String version) {
            this.modId = modId;
            testedVersion = version;
            return this;
        }

        public Builder logic(String testedFingerprint, String... methods) {
            this.testedFingerprint = testedFingerprint;
            logic = methods;
            return this;
        }

        public Builder sameLogicAs(String... fingerprints) {
            equivalentFingerprints.addAll(Arrays.asList(fingerprints));
            return this;
        }

        public void register(ChunkPredictor predictor) {
            Predictions.register(id, new Registration(this, predictor));
        }
    }

}
