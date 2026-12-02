package com.cosmos.retrolocater.api;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.compat.prediction.PredictionConfirmer;
import com.cosmos.retrolocater.compat.prediction.Predictions;
import com.cosmos.retrolocater.locate.BiomeHomes;
import com.cosmos.retrolocater.locate.BiomeLocator;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.locate.StructureLocateHandler;
import com.cosmos.retrolocater.record.StructureRecorder;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.biome.BiomeProviderSingle;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * Entry points for mods (or compat code) that want their structures to work with /locate
 * beyond what Retro Locator Almanac detects on its own.
 */
public final class RetroLocaterAPI {

    /**
     * Source of structures whose positions are computed from the seed, see {@link StructureEntry#canFindUnexplored()}
     */
    public static final String SOURCE_PREDICTED = "predicted";

    /**
     * The reliability of structures whose position follows from the seed alone: vanilla's, other MapGen structures,
     * pieces mods add to villages, dungeons a mod plans ahead
     */
    private static final PredictionReliability EXACT = new PredictionReliability(Reliability.EXACT, false, "", null, null);

    private static final Map<String, IStructureLocator> LOCATORS = new LinkedHashMap<>();
    private static final List<IStructureSource> SOURCES = new ArrayList<>();

    private RetroLocaterAPI() {
    }

    /**
     * Registers a locator that can predict where a structure is, e.g. from the world seed.
     *
     * @param id structure id shown in /locate, preferably "modid:name"
     */
    public static synchronized void registerLocator(String id, IStructureLocator locator) {
        LOCATORS.put(id, locator);
    }

    /**
     * Registers a source of structures whose ids are only known at runtime.
     */
    public static synchronized void registerSource(IStructureSource source) {
        SOURCES.add(source);
    }

    /**
     * Remembers that a structure was generated, so /locate can find it later. Persisted with the world.
     * Pieces of the same structure placed close together are merged.
     *
     * @param id structure id shown in /locate, preferably "modid:name"
     */
    public static void recordStructure(World world, String id, StructureBoundingBox box) {
        StructureRecorder.record(world, id, box);
    }

    /**
     * Every structure /locate structure can currently find in the world, sorted by id. Vanilla structures are
     * included as "minecraft:Village" etc. once their generators are known in the dimension.
     */
    public static List<StructureEntry> listStructures(WorldServer world) {
        // What sources that plan ahead say of their structures; everything else found from the seed is exact
        Map<String, PredictionReliability> rated = new HashMap<>();
        for (IStructureSource source : getSources()) {
            if (source.findsUnexplored()) {
                Reliability tier = source.reliability(world);
                if (tier != Reliability.EXACT) {
                    PredictionReliability reliability = new PredictionReliability(tier, false, source.getName(), null, null);
                    source.collectIds(world, id -> rated.put(id, reliability));
                }
            }
        }
        List<StructureEntry> entries = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : StructureLocateHandler.describeIds(world).entrySet()) {
            PredictionReliability reliability = null;
            if (entry.getValue().contains(SOURCE_PREDICTED)) {
                // Retro Locator Almanac's own predictions are rated in testing
                reliability = Predictions.reliability(entry.getKey());
                if (reliability == null) {
                    reliability = rated.getOrDefault(entry.getKey(), EXACT);
                }
            }
            entries.add(new StructureEntry(entry.getKey(), entry.getValue(), reliability));
        }
        return entries;
    }

    /**
     * The nearest structure, exactly like /locate structure: vanilla's lookup first, then every modded source.
     *
     * @param query a structure id, a name, or a pattern with '*'
     * @return the structure's position (its y is not meaningful), or null if none is known
     */
    @Nullable
    public static BlockPos locateStructure(WorldServer world, String query, BlockPos origin) {
        return world.findNearestStructure(query, origin, false);
    }

    /**
     * Like {@link #locateStructure(WorldServer, String, BlockPos)}, skipping candidate positions accepted by
     * {@code excluded} (only x and z are meaningful) so callers can locate the next nearest structure.
     */
    @Nullable
    public static BlockPos locateStructure(WorldServer world, String query, BlockPos origin, @Nullable Predicate<BlockPos> excluded) {
        return SearchPolicy.excluding(excluded, () -> world.findNearestStructure(query, origin, false));
    }

    /**
     * Horizontal matching radius (in blocks, along x and along z) within which two positions for {@code query}
     * should be treated as the same structure instance, accounting for predicted anchors vs. recorded centres.
     */
    public static int structureMatchRadius(String query) {
        return Predictions.exclusionRadius(query);
    }

    /**
     * The biomes that can be in this dimension, as far as can be told: the one biome of a single-biome dimension
     * (the vanilla nether and end), otherwise the registered biomes that a table of vanilla's and popular mods'
     * biomes doesn't place in another dimension. A mod dimension the table fully knows (the Twilight Forest, the
     * Betweenlands...) lists only its own biomes; biomes the table doesn't know are listed in every other dimension.
     * There is no general way to ask a dimension which biomes it generates. A mod's biomes that never generate or
     * can't be found are still listed in its dimension, see {@link #biomeStatus}; biomes this world's settings rule
     * out (Biomes O' Plenty's outside its world type) aren't.
     */
    public static List<Biome> listBiomes(WorldServer world) {
        BiomeProvider provider = world.getBiomeProvider();
        if (provider instanceof BiomeProviderSingle) {
            return Collections.singletonList(provider.getBiome(BlockPos.ORIGIN));
        }
        List<Biome> biomes = new ArrayList<>();
        for (Biome biome : ForgeRegistries.BIOMES.getValuesCollection()) {
            if (BiomeHomes.mayBeIn(biome, world)) {
                biomes.add(biome);
            }
        }
        return biomes;
    }

    /**
     * What is known about a biome {@link #listBiomes} gives for this dimension: whether it's known to be there, and
     * whether a search can find it at all
     */
    public static BiomeStatus biomeStatus(WorldServer world, Biome biome) {
        if (world.getBiomeProvider() instanceof BiomeProviderSingle) {
            return BiomeStatus.CONFIRMED;
        }
        if (BiomeHomes.neverGenerates(biome)) {
            return BiomeStatus.NEVER_GENERATES;
        }
        if (BiomeHomes.isUnlocatable(biome)) {
            return BiomeStatus.UNLOCATABLE;
        }
        return BiomeHomes.dimensionOf(world).equals(BiomeHomes.homeOf(biome, world)) ? BiomeStatus.CONFIRMED : BiomeStatus.UNCONFIRMED;
    }

    /**
     * The nearest block of a biome, exactly like /locate biome: from the seed, so unexplored areas too, within
     * biomes.searchRadius. Runs on the calling thread; when the biome isn't anywhere in the radius it takes about a
     * second.
     *
     * @return a position (its y is not meaningful), or null if there is none within the radius
     */
    @Nullable
    public static BlockPos locateBiome(WorldServer world, Biome biome, BlockPos origin) {
        return BiomeLocator.locate(world, Collections.singletonList(biome), origin, RetroLocaterConfig.biomes.searchRadius);
    }

    /**
     * Like {@link #locateBiome(WorldServer, Biome, BlockPos)}, skipping the connected biome regions around
     * {@code excludedSeeds} (flood-filled up to {@code maxRegionRadius} blocks from each seed) plus at least
     * {@code minSpacing} blocks horizontally around every seed.
     *
     * @return a position (its y is not meaningful), or null if no non-excluded instance is within the radius
     */
    @Nullable
    public static BlockPos locateBiome(WorldServer world, Biome biome, BlockPos origin,
                                       @Nullable Collection<BlockPos> excludedSeeds, int minSpacing, int maxRegionRadius) {
        return BiomeLocator.locate(world, Collections.singletonList(biome), origin, RetroLocaterConfig.biomes.searchRadius,
                excludedSeeds, minSpacing, maxRegionRadius);
    }

    /**
     * Like {@link #locateStructure}, but in the search's mode (see {@link SearchMode#forTier}): a prediction may first
     * be settled by generating the chunks it is decided in, trying the next ones while the structure doesn't appear,
     * or only structures that already generated may count.
     * The callback runs on the server thread, right away or a few ticks later, with the position (null if none), its
     * status, and how many predictions were ruled out on the way: when confirming gives up after
     * compat.confirmMaxSeconds or compat.confirmMaxCandidates, the next prediction comes back still unconfirmed.
     *
     * @param owner     a later call with the same owner replaces an unfinished one, e.g. one per compass
     * @param requester who searches; their choice only counts where the server lets them choose
     * @param requested how they want predictions treated, see {@link #canChooseSearchMode}
     * @return whether chunks are being generated, i.e. the callback comes later
     */
    public static boolean locateStructureConfirmed(WorldServer world, String query, BlockPos origin, Object owner, @Nullable ICommandSender requester,
                                                   SearchMode requested, ConfirmCallback callback) {
        return locateStructureConfirmed(world, query, origin, owner, requester, requested, null, callback);
    }

    /**
     * Like {@link #locateStructureConfirmed(WorldServer, String, BlockPos, Object, ICommandSender, SearchMode, ConfirmCallback)},
     * skipping candidate positions accepted by {@code excluded} (only x and z are meaningful).
     */
    public static boolean locateStructureConfirmed(WorldServer world, String query, BlockPos origin, Object owner, @Nullable ICommandSender requester,
                                                   SearchMode requested, @Nullable Predicate<BlockPos> excluded, ConfirmCallback callback) {
        return PredictionConfirmer.locate(world, query, origin, owner, PredictionConfirmer.effectiveMode(requester, requested), excluded, callback);
    }

    /**
     * {@link #locateStructureConfirmed} without how many predictions were ruled out
     */
    public static boolean locateStructureConfirmed(WorldServer world, String query, BlockPos origin, Object owner, @Nullable ICommandSender requester,
                                                   SearchMode requested, BiConsumer<BlockPos, PredictionStatus> callback) {
        return locateStructureConfirmed(world, query, origin, owner, requester, requested, (ConfirmCallback) (position, status, ruledOut) -> callback.accept(position, status));
    }

    /**
     * {@link #locateStructureConfirmed} as the server is set up, for searches no player chose a mode for
     */
    public static boolean locateStructureConfirmed(WorldServer world, String query, BlockPos origin, Object owner,
                                                   BiConsumer<BlockPos, PredictionStatus> callback) {
        return locateStructureConfirmed(world, query, origin, owner, null, SearchMode.DEFAULT, callback);
    }

    /**
     * What a search in a mode does with structures of a tier: PREDICT, CONFIRM or GENERATED. DEFAULT searches go as
     * the server is set up (compat.searchByReliability).
     */
    public static SearchMode searchModeFor(SearchMode mode, Reliability tier) {
        return SearchPolicy.forTier(mode, tier);
    }

    /**
     * Whether this player (or console) may choose a {@link SearchMode} for their searches
     */
    public static boolean canChooseSearchMode(ICommandSender requester) {
        return PredictionConfirmer.canChoose(requester);
    }

    /**
     * Whether a {@link #locateStructureConfirmed} call with this owner is still generating chunks
     */
    public static boolean isConfirming(Object owner) {
        return PredictionConfirmer.isRunning(owner);
    }

    /**
     * Whether a position returned by {@link #locateStructure} is only a seed-based prediction that may not exist,
     * or a structure that is known to be there. Call it again later: once the chunks generate, an unconfirmed
     * prediction becomes confirmed or contradicted.
     *
     * @param query the same query that was passed to locateStructure
     */
    public static PredictionStatus predictionStatus(WorldServer world, String query, BlockPos position) {
        return Predictions.status(world, query, position);
    }

    /**
     * How far the seed-based prediction behind a position returned by {@link #locateStructure} can be trusted,
     * null if the position isn't a prediction
     *
     * @param query the same query that was passed to locateStructure
     */
    @Nullable
    public static PredictionReliability predictionReliability(WorldServer world, String query, BlockPos position) {
        return Predictions.reliabilityAt(world, query, position);
    }

    public static synchronized Map<String, IStructureLocator> getLocators() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(LOCATORS));
    }

    public static synchronized List<IStructureSource> getSources() {
        return Collections.unmodifiableList(new ArrayList<>(SOURCES));
    }

}
