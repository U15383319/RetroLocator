package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.google.common.collect.ImmutableMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Astral Sorcery's shrines and ruins. How likely a chunk gets one depends on how far the nearest one of the same kind
 * is, so where they end up depends on the order chunks generate in and can't be predicted. Astral Sorcery keeps
 * every one it placed, by kind (StructureGenBuffer, saved with the world), which also covers the ones from before
 * Retro Locator Almanac was installed and tells the kinds apart: the generic capture only sees AstralWorldGenerator.
 */
public final class AstralSorceryCompat extends ModRecordSource {

    private static final String MOD_ID = "astralsorcery";
    /**
     * StructureGenBuffer.StructureType to id
     */
    private static final Map<String, String> NAMES = ImmutableMap.of(
            "MOUNTAIN", "ancient_shrine",
            "DESERT", "desert_shrine",
            "SMALL", "small_shrine",
            "TREASURE", "treasure_shrine",
            "SMALL_RUIN", "small_ruin");

    private final Method getOrLoadData;
    private final Object structureGenKey;
    private final Field generatedStructures;

    private AstralSorceryCompat() throws ReflectiveOperationException {
        super("Astral Sorcery");
        Class<?> manager = Class.forName("hellfirepvp.astralsorcery.common.data.world.WorldCacheManager");
        Class<?> saveKey = Class.forName("hellfirepvp.astralsorcery.common.data.world.WorldCacheManager$SaveKey");
        getOrLoadData = manager.getMethod("getOrLoadData", World.class, saveKey);
        structureGenKey = saveKey.getField("STRUCTURE_GEN").get(null);
        generatedStructures = Class.forName("hellfirepvp.astralsorcery.common.data.world.data.StructureGenBuffer").getDeclaredField("generatedStructures");
        generatedStructures.setAccessible(true);
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.astralSorcery || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            RetroLocaterAPI.registerSource(new AstralSorceryCompat());
        } catch (ReflectiveOperationException | LinkageError e) {
            RetroLocater.LOGGER.warn("Unsupported Astral Sorcery version, its structures are only recorded as they generate", e);
            return;
        }
        RetroLocaterConfig.disableForCompat(MOD_ID + ":AstralWorldGenerator");
    }

    @Override
    protected Map<String, List<BlockPos>> read(WorldServer world) throws ReflectiveOperationException {
        Map<String, List<BlockPos>> found = new HashMap<>();
        Object buffer = getOrLoadData.invoke(null, world, structureGenKey);
        if (buffer == null) {
            return found;
        }
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) generatedStructures.get(buffer)).entrySet()) {
            String type = ((Enum<?>) entry.getKey()).name();
            String id = StructureQuery.toId(MOD_ID, NAMES.getOrDefault(type, type.toLowerCase(Locale.ROOT)));
            for (Object position : new ArrayList<>((List<?>) entry.getValue())) {
                found.computeIfAbsent(id, k -> new ArrayList<>()).add((BlockPos) position);
            }
        }
        return found;
    }

}
