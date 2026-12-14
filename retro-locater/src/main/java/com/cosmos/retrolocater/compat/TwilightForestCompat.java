package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.IStructureSource;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.locate.StructureQuery;
import cpw.mods.fml.common.Loader;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The Twilight Forest (1.7.10): queries TFFeature's deterministic 16x16-chunk region grid directly
 * via reflection (getFeatureForRegion + getNearestCenterXYZ) without generating chunks.
 * Locates all 16+ major Twilight Forest landmarks (Naga Courtyard, Lich Tower, Hydra Lair,
 * Labyrinth, Dark Tower, Knight Stronghold, Yeti Lairs, Ice Tower, Troll Lairs, Final Castle,
 * Hollow Hills, Hedge Maze, Quest Grove, Mushroom Tower) exactly, unexplored areas included.
 */
public final class TwilightForestCompat implements IStructureSource {

    private static final String MOD_ID = "TwilightForest";
    private static final String NAMESPACE = "twilightforest";

    private final Class<?> tfChunkManagerClass;
    private final Method getFeatureForRegion;
    private final Method getNearestCenterXYZ;
    private final Field featureNameField;
    private final Field featureEnabledField;
    private final Object featureNothing;
    private final Map<String, Object> featuresById = new LinkedHashMap<>();

    private TwilightForestCompat() throws ReflectiveOperationException {
        tfChunkManagerClass = Class.forName("twilightforest.world.TFWorldChunkManager");
        Class<?> tfFeatureClass = Class.forName("twilightforest.TFFeature");
        getFeatureForRegion = tfFeatureClass.getMethod("getFeatureForRegion", int.class, int.class, World.class);
        getNearestCenterXYZ = tfFeatureClass.getMethod("getNearestCenterXYZ", int.class, int.class, World.class);
        featureNameField = tfFeatureClass.getField("name");
        featureEnabledField = tfFeatureClass.getField("isStructureEnabled");
        featureNothing = tfFeatureClass.getField("nothing").get(null);

        Object[] featureList = (Object[]) tfFeatureClass.getField("featureList").get(null);
        for (Object feature : featureList) {
            if (feature == null || feature == featureNothing) {
                continue;
            }
            if (!featureEnabledField.getBoolean(feature)) {
                continue;
            }
            String rawName = (String) featureNameField.get(feature);
            if (rawName != null && !rawName.trim().isEmpty()) {
                String id = toId(rawName);
                featuresById.putIfAbsent(id, feature);
            }
        }
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.twilightForest || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            RetroLocaterAPI.registerSource(new TwilightForestCompat());
            RetroLocater.LOGGER.info("Twilight Forest 1.7.10 landmarks can be located directly from TFFeature");
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            RetroLocater.LOGGER.warn("Unsupported Twilight Forest version, falling back to generic MapGenStructure tracking", e);
        }
    }

    private boolean isTwilightWorld(WorldServer world) {
        return world.getWorldChunkManager() != null && tfChunkManagerClass.isInstance(world.getWorldChunkManager());
    }

    private static String toId(String rawName) {
        return StructureQuery.toId(NAMESPACE, rawName.trim().toLowerCase(Locale.ROOT).replace(' ', '_'));
    }

    @Override
    public String getName() {
        return "Twilight Forest";
    }

    @Override
    public boolean findsUnexplored() {
        return true;
    }

    @Override
    public void collectIds(WorldServer world, Consumer<String> ids) {
        if (isTwilightWorld(world)) {
            featuresById.keySet().forEach(ids);
        }
    }

    @Override
    public void locate(WorldServer world, Predicate<String> matches, BlockPos origin, boolean findUnexplored, Consumer<BlockPos> candidates) {
        if (!isTwilightWorld(world)) {
            return;
        }
        if (featuresById.keySet().stream().noneMatch(matches)) {
            return;
        }
        int originRegionX = ((origin.getX() >> 4) + 8) >> 4;
        int originRegionZ = ((origin.getZ() >> 4) + 8) >> 4;
        int maxRing = Math.max(16, RetroLocaterConfig.compat.predictionSearchRadius / 256 + 2);
        long bestDistSq = Long.MAX_VALUE;
        for (int ring = 0; ring <= maxRing; ring++) {
            long minRingBlocks = Math.max(0L, (long) (ring - 1) * 256L);
            if (minRingBlocks * minRingBlocks > bestDistSq) {
                return;
            }
            for (int dx = -ring; dx <= ring; dx++) {
                boolean onX = dx == -ring || dx == ring;
                for (int dz = -ring; dz <= ring; dz++) {
                    if (!onX && dz != -ring && dz != ring) {
                        continue;
                    }
                    int regionX = originRegionX + dx;
                    int regionZ = originRegionZ + dz;
                    int sampleChunkX = regionX * 16;
                    int sampleChunkZ = regionZ * 16;
                    BlockPos found = checkRegion(world, sampleChunkX, sampleChunkZ, matches);
                    if (found != null && SearchPolicy.allowsExact(world, found) && !SearchPolicy.isExcluded(found)) {
                        long bx = (long) found.getX() - origin.getX();
                        long bz = (long) found.getZ() - origin.getZ();
                        long distSq = bx * bx + bz * bz;
                        if (distSq < bestDistSq) {
                            bestDistSq = distSq;
                        }
                        candidates.accept(found);
                    }
                }
            }
        }
    }

    @Nullable
    private BlockPos checkRegion(WorldServer world, int chunkX, int chunkZ, Predicate<String> matches) {
        try {
            Object feature = getFeatureForRegion.invoke(null, chunkX, chunkZ, world);
            if (feature == null || feature == featureNothing || !featureEnabledField.getBoolean(feature)) {
                return null;
            }
            String rawName = (String) featureNameField.get(feature);
            if (rawName == null || !matches.test(toId(rawName))) {
                return null;
            }
            ChunkCoordinates center = (ChunkCoordinates) getNearestCenterXYZ.invoke(null, chunkX, chunkZ, world);
            return center == null ? null : BlockPos.from(center);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

}
