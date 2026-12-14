package com.cosmos.retrolocater.api;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.compat.prediction.PredictionConfirmer;
import com.cosmos.retrolocater.compat.prediction.Predictions;
import com.cosmos.retrolocater.locate.BiomeHomes;
import com.cosmos.retrolocater.locate.BiomeLocator;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.locate.StructureLocateHandler;
import com.cosmos.retrolocater.poi.PoiTracker;
import com.cosmos.retrolocater.record.StructureRecorder;
import net.minecraft.command.ICommandSender;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.biome.WorldChunkManagerHell;
import net.minecraft.world.gen.structure.StructureBoundingBox;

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
 * Public entry points for mods (including future 1.7.10 compass addons) and compat code.
 */
public final class RetroLocaterAPI {

    public static final String SOURCE_PREDICTED = "predicted";
    public static final int DEFAULT_MATCH_RADIUS = 32;

    private static final PredictionReliability EXACT = new PredictionReliability(Reliability.EXACT, false, "", null, null);

    private static final Map<String, IStructureLocator> LOCATORS = new LinkedHashMap<>();
    private static final List<IStructureSource> SOURCES = new ArrayList<>();

    private RetroLocaterAPI() {
    }

    public static synchronized void registerLocator(String id, IStructureLocator locator) {
        LOCATORS.put(id, locator);
    }

    public static synchronized void registerSource(IStructureSource source) {
        SOURCES.add(source);
    }

    public static void recordStructure(World world, String id, StructureBoundingBox box) {
        StructureRecorder.record(world, id, box);
    }

    public static List<StructureEntry> listStructures(WorldServer world) {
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
                reliability = Predictions.reliability(entry.getKey());
                if (reliability == null) {
                    reliability = rated.getOrDefault(entry.getKey(), EXACT);
                }
            }
            entries.add(new StructureEntry(entry.getKey(), entry.getValue(), reliability));
        }
        return entries;
    }

    @Nullable
    public static BlockPos locateStructure(WorldServer world, String query, BlockPos origin) {
        return StructureLocateHandler.locate(world, query, origin, false);
    }

    @Nullable
    public static BlockPos locateStructure(WorldServer world, String query, BlockPos origin, @Nullable Predicate<BlockPos> excluded) {
        return SearchPolicy.excluding(excluded, () -> StructureLocateHandler.locate(world, query, origin, false));
    }

    @Nullable
    public static BlockPos locateStructure(WorldServer world, String query, BlockPos origin, SearchMode mode, @Nullable Predicate<BlockPos> excluded) {
        return SearchPolicy.during(mode, excluded, () -> StructureLocateHandler.locate(world, query, origin, false));
    }

    public static int structureMatchRadius(String query) {
        return Predictions.exclusionRadius(query);
    }

    public static boolean locateStructureConfirmed(WorldServer world, String query, BlockPos origin, Object owner,
                                                   @Nullable ICommandSender requester, SearchMode requested, ConfirmCallback callback) {
        return locateStructureConfirmed(world, query, origin, owner, requester, requested, null, callback);
    }

    public static boolean locateStructureConfirmed(WorldServer world, String query, BlockPos origin, Object owner,
                                                   @Nullable ICommandSender requester, SearchMode requested,
                                                   @Nullable Predicate<BlockPos> excluded, ConfirmCallback callback) {
        return PredictionConfirmer.locate(world, query, origin, owner, PredictionConfirmer.effectiveMode(requester, requested), excluded, callback);
    }

    public static boolean locateStructureConfirmed(WorldServer world, String query, BlockPos origin, Object owner,
                                                   @Nullable ICommandSender requester, SearchMode requested,
                                                   BiConsumer<BlockPos, PredictionStatus> callback) {
        return locateStructureConfirmed(world, query, origin, owner, requester, requested,
                (ConfirmCallback) (position, status, ruledOut) -> callback.accept(position, status));
    }

    public static boolean isConfirming(Object owner) {
        return PredictionConfirmer.isRunning(owner);
    }

    public static PredictionStatus predictionStatus(WorldServer world, String query, BlockPos position) {
        return Predictions.status(world, query, position);
    }

    @Nullable
    public static PredictionReliability predictionReliability(WorldServer world, String query, BlockPos position) {
        return Predictions.reliabilityAt(world, query, position);
    }

    public static List<BiomeGenBase> listBiomes(WorldServer world) {
        WorldChunkManager manager = world.getWorldChunkManager();
        if (manager instanceof WorldChunkManagerHell) {
            BiomeGenBase single = manager.getBiomeGenAt(0, 0);
            return single == null ? Collections.emptyList() : Collections.singletonList(single);
        }
        List<BiomeGenBase> biomes = new ArrayList<>();
        for (BiomeGenBase biome : BiomeLocator.allRegisteredBiomes()) {
            if (BiomeHomes.mayBeIn(biome, world)) {
                biomes.add(biome);
            }
        }
        return biomes;
    }

    public static BiomeStatus biomeStatus(WorldServer world, BiomeGenBase biome) {
        if (world.getWorldChunkManager() instanceof WorldChunkManagerHell) {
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

    @Nullable
    public static BlockPos locateBiome(WorldServer world, BiomeGenBase biome, BlockPos origin) {
        return BiomeLocator.locate(world, Collections.singletonList(biome), origin, RetroLocaterConfig.biomes.searchRadius);
    }

    @Nullable
    public static BlockPos locateBiome(WorldServer world, BiomeGenBase biome, BlockPos origin,
                                       @Nullable Collection<BlockPos> excludedSeeds, int minSpacing, int maxRegionRadius) {
        return BiomeLocator.locate(world, Collections.singletonList(biome), origin, RetroLocaterConfig.biomes.searchRadius,
                excludedSeeds, minSpacing, maxRegionRadius);
    }

    public static SearchMode searchModeFor(SearchMode mode, Reliability tier) {
        return SearchPolicy.forTier(mode, tier);
    }

    public static boolean canChooseSearchMode(ICommandSender requester) {
        return PredictionConfirmer.canChoose(requester);
    }

    /**
     * Option A loot tracking API for loot compass integration.
     */
    @Nullable
    public static PoiTracker.Found locateUnopenedLoot(WorldServer world, @Nullable String categoryFilter, BlockPos origin, int radius) {
        return PoiTracker.findNearest(world, PoiTracker.LOOT_CHEST, categoryFilter, origin, radius);
    }

    @Nullable
    public static PoiTracker.Found locateUnopenedLoot(WorldServer world, @Nullable String categoryFilter, BlockPos origin, int radius, int maxVerticalDistance) {
        return PoiTracker.findNearestLoot(world, categoryFilter, origin, radius, maxVerticalDistance);
    }

    public static synchronized Map<String, IStructureLocator> getLocators() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(LOCATORS));
    }

    public static synchronized List<IStructureSource> getSources() {
        return Collections.unmodifiableList(new ArrayList<>(SOURCES));
    }

}
