package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.IStructureLocator;
import com.cosmos.retrolocater.api.IStructureSource;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.record.StructureRecordData;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Answers structure lookups that the world's chunk generator could not, by asking every structure source.
 */
public final class StructureLocateHandler {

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
                    result.offer(entry.getValue().locate(world, origin, findUnexplored));
                } catch (Exception e) {
                    RetroLocater.LOGGER.warn("Locator for {} failed", entry.getKey(), e);
                }
            }
            for (IStructureSource source : RetroLocaterAPI.getSources()) {
                try {
                    source.locate(world, id -> query.matches(id) && !RetroLocaterConfig.isStructureDisabled(id), origin, findUnexplored, result::offer);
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
        Set<String> ids = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String id : RetroLocaterAPI.getLocators().keySet()) {
            if (!RetroLocaterConfig.isStructureDisabled(id)) {
                ids.add(id);
            }
        }
        for (IStructureSource source : RetroLocaterAPI.getSources()) {
            try {
                source.collectIds(world, id -> {
                    if (!RetroLocaterConfig.isStructureDisabled(id)) {
                        ids.add(id);
                    }
                });
            } catch (Exception e) {
                RetroLocater.LOGGER.warn("Structure source {} failed", source.getClass().getName(), e);
            }
        }
        MapGenStructureTracker.collectIds(world, ids);
        StructureRecordData.get(world).collectIds(ids);
        return ids;
    }

}
