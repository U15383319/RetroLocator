package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.IStructureLocator;
import com.cosmos.retrolocater.api.IStructureSource;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.record.StructureRecordData;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Answers structure lookups that the world's chunk generator could not, by asking every structure source.
 */
public final class StructureLocateHandler {

    private static final String PREDICTED = RetroLocaterAPI.SOURCE_PREDICTED;
    private static final int[][] PROBE_DIRECTIONS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final int[] PROBE_RADII = {256, 512, 1024, 2048, 4096};

    private static boolean locating;

    private StructureLocateHandler() {
    }

    @Nullable
    public static BlockPos locate(WorldServer world, String name, BlockPos origin, boolean findUnexplored) {
        // A locator calling World#findNearestStructure would otherwise recurse back here
        if (locating || name == null || name.trim().isEmpty()) {
            return null;
        }
        locating = true;
        try {
            StructureQuery query = StructureQuery.parse(name);
            NearestResult result = new NearestResult(origin);
            for (Map.Entry<String, IStructureLocator> entry : RetroLocaterAPI.getLocators().entrySet()) {
                if (!query.matches(entry.getKey()) || RetroLocaterConfig.isStructureDisabled(entry.getKey())) {
                    continue;
                }
                try {
                    IStructureLocator locator = entry.getValue();
                    if (locator.canGenerateIn(world)) {
                        BlockPos found = locator.locate(world, origin, findUnexplored);
                        if (found != null && SearchPolicy.isExcluded(found)) {
                            probeExcluded(origin, result, probe -> locator.locate(world, probe, findUnexplored));
                        } else {
                            result.offer(found);
                        }
                    }
                } catch (Exception e) {
                    RetroLocater.LOGGER.warn("Locator for {} failed", entry.getKey(), e);
                }
            }
            for (IStructureSource source : RetroLocaterAPI.getSources()) {
                try {
                    // A source that knows structures ahead of their chunks rates them; the search may only want generated ones
                    Reliability tier = source.findsUnexplored() ? source.reliability(world) : null;
                    Consumer<BlockPos> candidates = tier != null ? pos -> {
                        if (pos != null && SearchPolicy.allows(tier, world, pos)) {
                            result.offer(pos);
                        }
                    } : result::offer;
                    source.locate(world, id -> query.matches(id) && !RetroLocaterConfig.isStructureDisabled(id), origin, findUnexplored, candidates);
                } catch (Exception e) {
                    RetroLocater.LOGGER.warn("Structure source {} failed", source.getClass().getName(), e);
                }
            }
            MapGenStructureTracker.locate(world, query, origin, findUnexplored, result);
            StructureRecordData.get(world).findNearest(query, result);
            return result.get();
        } finally {
            locating = false;
        }
    }

    /**
     * Every structure id /locate can currently answer in this world, for tab completion.
     */
    public static Set<String> knownIds(WorldServer world) {
        return describeIds(world).keySet();
    }

    /**
     * Every structure id /locate can currently answer in this world, sorted, with where /locate gets it from:
     * "predicted" (positions computed from the seed or planned ahead, unexplored areas included), "recorded xN" (N instances
     * remembered as they generated) or the name of an API structure source.
     */
    public static Map<String, List<String>> describeIds(WorldServer world) {
        Map<String, List<String>> ids = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Map.Entry<String, IStructureLocator> entry : RetroLocaterAPI.getLocators().entrySet()) {
            try {
                if (entry.getValue().canGenerateIn(world)) {
                    describe(ids, entry.getKey(), PREDICTED);
                }
            } catch (Exception e) {
                RetroLocater.LOGGER.warn("Locator for {} failed", entry.getKey(), e);
            }
        }
        for (IStructureSource source : RetroLocaterAPI.getSources()) {
            try {
                source.collectIds(world, id -> {
                    describe(ids, id, source.getName());
                    if (source.findsUnexplored()) {
                        describe(ids, id, PREDICTED);
                    }
                });
            } catch (Exception e) {
                RetroLocater.LOGGER.warn("Structure source {} failed", source.getClass().getName(), e);
            }
        }
        List<String> mapGenIds = new ArrayList<>();
        MapGenStructureTracker.collectIds(world, mapGenIds);
        for (String id : mapGenIds) {
            describe(ids, id, PREDICTED);
        }
        Map<String, Integer> recorded = new HashMap<>();
        StructureRecordData.get(world).collectCounts(recorded);
        for (Map.Entry<String, Integer> entry : recorded.entrySet()) {
            describe(ids, entry.getKey(), "recorded x" + entry.getValue());
        }
        return ids;
    }

    private static void describe(Map<String, List<String>> ids, String id, String source) {
        if (!RetroLocaterConfig.isStructureDisabled(id)) {
            List<String> sources = ids.computeIfAbsent(id, k -> new ArrayList<>());
            if (!sources.contains(source)) {
                sources.add(source);
            }
        }
    }

    /**
     * Fallback for black-box locators (e.g. modded chunk generators whose own getNearestStructurePos does not accept
     * exclusions): probes outwards from {@code origin} in 8 directions and feeds non-excluded answers into {@code result}.
     */
    static void probeExcluded(BlockPos origin, NearestResult result, Function<BlockPos, BlockPos> locate) {
        int maxRadius = Math.max(4096, RetroLocaterConfig.compat.predictionSearchRadius);
        for (int radius : PROBE_RADII) {
            if (radius > maxRadius) {
                break;
            }
            boolean foundOnRing = false;
            for (int[] dir : PROBE_DIRECTIONS) {
                BlockPos probe = new BlockPos(origin.getX() + dir[0] * radius, origin.getY(), origin.getZ() + dir[1] * radius);
                BlockPos candidate = locate.apply(probe);
                if (candidate != null && !SearchPolicy.isExcluded(candidate)) {
                    result.offer(candidate);
                    foundOnRing = true;
                }
            }
            if (foundOnRing) {
                return;
            }
        }
    }

}
