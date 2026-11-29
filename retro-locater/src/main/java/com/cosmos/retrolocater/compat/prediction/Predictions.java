package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.biome.BiomeProviderSingle;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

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
import java.util.function.Predicate;

/**
 * Structures whose positions are predicted chunk by chunk. Each one is registered as a Retro Locator Almanac locator, in
 * most cases under the same id its recorded instances have, so /locate takes whichever is nearer: a predicted one
 * (also in unexplored chunks) or a recorded one.
 */
public final class Predictions {

    /**
     * Cached answers per structure and dimension, in regions of 32 by 32 chunks; the answer for a chunk never
     * changes within a world
     */
    private static final int CACHED_REGIONS = 4096;
    /**
     * By default, a prediction and a recorded instance this close (in blocks) are the same structure
     */
    public static final int MATCH_DISTANCE = 32;

    private static final Map<String, Registration> PREDICTORS = new LinkedHashMap<>();
    private static final Map<String, ChunkCache<Prediction>> CACHE = new HashMap<>();
    private static final List<Runnable> CACHE_CLEARERS = new ArrayList<>();

    private Predictions() {
    }

    /**
     * Starts describing a predicted structure; {@link Builder#register} makes it locatable
     */
    public static Builder define(String id) {
        return new Builder(id);
    }

    private static synchronized void register(String id, Registration registration) {
        // Recorded in full even when not predicted
        WorldGenCapture.markKnownStructure(registration.recordedId);
        if (RetroLocaterConfig.isPredictionDisabled(id)) {
            return;
        }
        PREDICTORS.put(id, registration);
        RetroLocaterAPI.registerLocator(id, new IStructureLocator() {
            @Override
            public BlockPos locate(WorldServer world, BlockPos origin, boolean findUnexplored) {
                // The search's mode may only want the ones of this tier that already generated, which the records know
                return SearchPolicy.forTier(registration.reliability.getReliability()) == SearchMode.GENERATED ? null : Predictions.locate(id, world, origin);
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

    /**
     * The tiers of the predictions a query names that a search in this mode leaves out, only finding where they
     * already generated: to tell a player why nothing was found
     */
    public static Set<Reliability> tiersLeftOut(WorldServer world, String query, SearchMode mode) {
        StructureQuery parsed = StructureQuery.parse(query);
        Set<Reliability> tiers = EnumSet.noneOf(Reliability.class);
        Map<String, Registration> registrations;
        synchronized (Predictions.class) {
            registrations = new LinkedHashMap<>(PREDICTORS);
        }
        for (Map.Entry<String, Registration> entry : registrations.entrySet()) {
            Reliability tier = entry.getValue().reliability.getReliability();
            if (parsed.matches(entry.getKey()) && entry.getValue().possibleIn.test(world) && SearchPolicy.forTier(mode, tier) == SearchMode.GENERATED) {
                tiers.add(tier);
            }
        }
        return tiers;
    }

    /**
     * How far a predicted structure can be trusted, null if it isn't predicted
     */
    @Nullable
    public static PredictionReliability reliability(String id) {
        Registration registration = get(id);
        return registration == null ? null : registration.reliability;
    }

    /**
     * How far (in blocks, along x and along z) two positions of the structure named by {@code query} may be apart
     * and still be the same instance (e.g. a predicted anchor and the structure that really generated there).
     */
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

    /**
     * Also clear a predictor's own cache when the world closes
     */
    static synchronized void onClearCaches(Runnable clear) {
        CACHE_CLEARERS.add(clear);
    }

    /**
     * The prediction for one chunk, cached
     */
    public static Prediction predict(String id, WorldServer world, int chunkX, int chunkZ) {
        Registration registration = get(id);
        if (registration == null) {
            return Prediction.NONE;
        }
        ChunkCache<Prediction> cache;
        synchronized (Predictions.class) {
            cache = CACHE.computeIfAbsent(id + "@" + world.provider.getDimension(), k -> new ChunkCache<>(Prediction.NONE, CACHED_REGIONS));
        }
        Prediction prediction = cache.get(chunkX, chunkZ);
        if (prediction == null) {
            prediction = registration.predictor.predict(world, chunkX, chunkZ).inChunk(chunkX, chunkZ);
            cache.put(chunkX, chunkZ, prediction);
        }
        return prediction;
    }

    /**
     * The biome a mod sees at a position while generating there, without generating anything: the chunk's own
     * biomes once it exists, otherwise just this one column from the biome generator (much cheaper than the
     * 16 by 16 block World#getBiome computes and caches for an unloaded chunk).
     */
    public static Biome biomeAt(WorldServer world, int x, int z) {
        BlockPos pos = new BlockPos(x, 0, z);
        if (world.isBlockLoaded(pos)) {
            return world.getBiome(pos);
        }
        return world.getBiomeProvider().getBiomes(null, x, z, 1, 1, false)[0];
    }

    /**
     * Whether the dimension can have a biome the test accepts. Exact for single-biome dimensions such as the
     * nether and the end; any other may have any biome as far as this can tell cheaply.
     */
    static boolean mayHaveBiome(WorldServer world, Predicate<Biome> test) {
        BiomeProvider provider = world.getBiomeProvider();
        return !(provider instanceof BiomeProviderSingle) || test.test(provider.getBiome(BlockPos.ORIGIN));
    }

    /**
     * Nearest predicted instance that hasn't generated yet, searching square rings of chunks outwards until no
     * closer one is possible. Generated instances are left to the recorded ones, which know their real position.
     */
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
            // Every position predicted for this ring is at least this far away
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
                    if (position == null || SearchPolicy.isExcluded(position) || isContradicted(registration, records, prediction)
                            || recordedHere && isConfirmed(registration, records, prediction.getAnchor())) {
                        continue;
                    }
                    long x = position.getX() - origin.getX();
                    long z = position.getZ() - origin.getZ();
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

    /**
     * Whether a located position is one of the seed-based predictions of a structure the query names, and how
     * sure that prediction is now.
     */
    public static PredictionStatus status(WorldServer world, String query, BlockPos position) {
        Match match = find(world, query, position);
        return match == null ? PredictionStatus.NOT_PREDICTED : status(world, match.registration, match.prediction);
    }

    /**
     * How far the prediction that put a structure the query names at this position can be trusted, null if no
     * prediction did
     */
    @Nullable
    public static PredictionReliability reliabilityAt(WorldServer world, String query, BlockPos position) {
        Match match = find(world, query, position);
        return match == null ? null : match.registration.reliability;
    }

    private static PredictionStatus status(WorldServer world, Registration registration, Prediction prediction) {
        StructureRecordData records = StructureRecordData.get(world);
        if (isConfirmed(registration, records, prediction.getAnchor())) {
            return PredictionStatus.CONFIRMED;
        }
        return isContradicted(registration, records, prediction) ? PredictionStatus.CONTRADICTED : PredictionStatus.UNCONFIRMED;
    }

    /**
     * The chunks to generate so that the prediction behind this position settles, in order: a chunk is decorated
     * (where mods decide on their structures) once it and its east, south and south-east neighbours exist, so the
     * chunk the structure is decided in and those three come last. Structures that wait for all their neighbours to
     * be loaded (settle radius 1) get the whole square around it first. Null if the position isn't a prediction.
     */
    @Nullable
    public static List<ChunkPos> chunksToSettle(WorldServer world, String query, BlockPos position) {
        Match match = find(world, query, position);
        if (match == null) {
            return null;
        }
        int anchorX = match.prediction.getChunk().x;
        int anchorZ = match.prediction.getChunk().z;
        List<ChunkPos> last = new ArrayList<>();
        for (int[] offset : new int[][]{{0, 0}, {1, 0}, {0, 1}, {1, 1}}) {
            last.add(new ChunkPos(anchorX + offset[0], anchorZ + offset[1]));
        }
        List<ChunkPos> chunks = new ArrayList<>();
        int radius = match.registration.settleRadius;
        for (int dx = -radius; dx <= radius + 1; dx++) {
            for (int dz = -radius; dz <= radius + 1; dz++) {
                ChunkPos chunk = new ChunkPos(anchorX + dx, anchorZ + dz);
                if (radius > 0 && !last.contains(chunk) && (dx <= radius && dz <= radius)) {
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

    /**
     * The predictions nearest to a position, whatever became of them, with their status: for checking how many
     * predictions turn out to be there
     */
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

    /**
     * The prediction that put a structure at this position, looking at every chunk it could have come from
     */
    @Nullable
    private static Prediction findPredictionAt(String id, Registration registration, WorldServer world, BlockPos position) {
        // Plus one chunk: positions are often in the chunk east or south of the one they are decided in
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

    /**
     * Whether an instance was recorded close enough to the prediction's anchor to be the predicted structure
     */
    public static boolean isConfirmed(Registration registration, StructureRecordData records, BlockPos anchor) {
        return records.hasRecordNear(registration.recordedId, anchor.getX(), anchor.getZ(), registration.matchDistance);
    }

    /**
     * Whether Retro Locator Almanac watched the chunks the structure is decided in generate and nothing was recorded there:
     * the mod decided against it after all (its own spacing rules, terrain, a deferred structure that never got
     * built...).
     */
    public static boolean isContradicted(Registration registration, StructureRecordData records, Prediction prediction) {
        return isSettled(registration, records, prediction) && !isConfirmed(registration, records, prediction.getAnchor());
    }

    /**
     * Whether the chunk the structure is decided in, and every chunk it waits for, has generated while Retro
     * Locater watched
     */
    public static boolean isSettled(Registration registration, StructureRecordData records, Prediction prediction) {
        ChunkPos chunk = prediction.getChunk();
        int radius = registration.settleRadius;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (!records.isWatched(chunk.x + dx, chunk.z + dz)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static final class Match {

        final Registration registration;
        final Prediction prediction;

        Match(Registration registration, Prediction prediction) {
            this.registration = registration;
            this.prediction = prediction;
        }

    }

    /**
     * One prediction from {@link #nearest}
     */
    public static final class Listed {

        private final BlockPos position;
        private final PredictionStatus status;
        private final long distanceSq;

        Listed(BlockPos position, PredictionStatus status, BlockPos origin) {
            this.position = position;
            this.status = status;
            long x = position.getX() - origin.getX();
            long z = position.getZ() - origin.getZ();
            distanceSq = x * x + z * z;
        }

        public BlockPos getPosition() {
            return position;
        }

        public PredictionStatus getStatus() {
            return status;
        }

    }

    static void warnUnsupported(String mod, Throwable e) {
        RetroLocater.LOGGER.warn("Unsupported {} version, its structures can only be found where they already generated", mod, e);
    }

    /**
     * How a predicted structure is matched with the instances recorded when it really generates
     */
    public static final class Registration {

        private final String recordedId;
        private final int matchDistance;
        private final int reach;
        private final int settleRadius;
        private final Predicate<WorldServer> possibleIn;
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
            ModContainer mod = Loader.instance().getIndexedModList().get(builder.modId);
            fingerprint = builder.logic.length > 0 ? LogicFingerprint.of(builder.logic) : null;
            boolean sameLogic = fingerprint != null && (fingerprint.equals(builder.testedFingerprint) || builder.equivalentFingerprints.contains(fingerprint));
            reliability = new PredictionReliability(builder.reliability, builder.dependsOnExploration, mod != null ? mod.getName() : builder.modId,
                    builder.testedVersion, mod != null ? mod.getVersion() : null, sameLogic);
            RetroLocater.LOGGER.debug("Logic fingerprint of {}: {} (tested {})", builder.id, fingerprint, builder.testedFingerprint);
            this.predictor = predictor;
        }

        public String getRecordedId() {
            return recordedId;
        }

        public int getMatchDistance() {
            return matchDistance;
        }

        /**
         * See {@link Builder#logic}; null if the mod's methods couldn't be read
         */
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

        /**
         * The id the structure's instances are recorded under when they generate, if it isn't the same
         */
        public Builder recordedAs(String recordedId) {
            this.recordedId = recordedId;
            return this;
        }

        /**
         * How far (in blocks) a recorded instance's center can be from the prediction's anchor
         */
        public Builder matchDistance(int matchDistance) {
            this.matchDistance = matchDistance;
            return this;
        }

        /**
         * How far (in blocks) a predicted position can be from the chunk it was predicted for
         */
        public Builder reach(int reach) {
            this.reach = reach;
            return this;
        }

        /**
         * How many chunks around its anchor must have generated before a missing structure counts as not there
         */
        public Builder settleRadius(int settleRadius) {
            this.settleRadius = settleRadius;
            return this;
        }

        /**
         * Whether the structure can generate in a world at all (its dimension, the mod's config, the biomes there),
         * so it isn't listed or searched for where it never can
         */
        public Builder possibleIn(Predicate<WorldServer> possibleIn) {
            this.possibleIn = possibleIn;
            return this;
        }

        /**
         * How often the structure was really there in testing; unknown when not set
         */
        public Builder reliability(Reliability reliability) {
            this.reliability = reliability;
            return this;
        }

        /**
         * How often it is really there depends on the order chunks generate in, i.e. on how the world is explored
         */
        public Builder dependsOnExploration() {
            dependsOnExploration = true;
            return this;
        }

        /**
         * The version of the mod the prediction was written and tested for, as Forge reports it
         */
        public Builder testedWith(String modId, String version) {
            this.modId = modId;
            testedVersion = version;
            return this;
        }

        /**
         * The mod methods the prediction replays ("pkg.Class#method"), and their fingerprint in the tested version
         * as a real installation has it. Another version whose methods have the same fingerprint keeps the rated
         * reliability.
         */
        public Builder logic(String testedFingerprint, String... methods) {
            this.testedFingerprint = testedFingerprint;
            logic = methods;
            return this;
        }

        /**
         * Fingerprints of other versions whose methods were read and found to decide the same way as the tested
         * one, though their bytecode differs (a variable that is never read, say); they keep the rated reliability too
         */
        public Builder sameLogicAs(String... fingerprints) {
            equivalentFingerprints.addAll(Arrays.asList(fingerprints));
            return this;
        }

        public void register(ChunkPredictor predictor) {
            Predictions.register(id, new Registration(this, predictor));
        }

    }

}
