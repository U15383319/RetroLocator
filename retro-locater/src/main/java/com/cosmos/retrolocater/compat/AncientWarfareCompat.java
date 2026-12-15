package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import cpw.mods.fml.common.Loader;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ancient Warfare 2 (1.7.10, modid "AncientWarfareStructure"):
 * Reads generated structures directly from AWGameData.INSTANCE.getData(world, StructureMap.class),
 * exposing each structure under its actual template name ("AncientWarfareStructure:<TemplateName>"),
 * including structures generated before Retro Locator Almanac was installed.
 */
public final class AncientWarfareCompat extends ModRecordSource {

    private static final String MOD_ID = "AncientWarfareStructure";
    private static final String PREFIX = MOD_ID + ":";

    private final Object awGameData;
    private final Method getDataMethod;
    private final Class<?> structureMapClass;
    private final Field mapField;
    private final Field mapsByDimensionField;
    private final Field worldMapField;
    private final Method entryGetName;
    private final Method entryGetBB;
    private final Method bbGetCenterX;
    private final Method bbGetCenterZ;

    private AncientWarfareCompat() throws ReflectiveOperationException {
        super("Ancient Warfare 2");
        Class<?> gameDataClass = Class.forName("net.shadowmage.ancientwarfare.core.gamedata.AWGameData");
        awGameData = gameDataClass.getField("INSTANCE").get(null);
        getDataMethod = gameDataClass.getMethod("getData", World.class, Class.class);

        structureMapClass = Class.forName("net.shadowmage.ancientwarfare.structure.gamedata.StructureMap");
        mapField = accessible(structureMapClass, "map");

        Class<?> dimMapClass = Class.forName("net.shadowmage.ancientwarfare.structure.gamedata.StructureMap$StructureDimensionMap");
        mapsByDimensionField = accessible(dimMapClass, "mapsByDimension");

        Class<?> worldMapClass = Class.forName("net.shadowmage.ancientwarfare.structure.gamedata.StructureMap$StructureWorldMap");
        worldMapField = accessible(worldMapClass, "worldMap");

        Class<?> entryClass = Class.forName("net.shadowmage.ancientwarfare.structure.world_gen.StructureEntry");
        entryGetName = entryClass.getMethod("getName");
        entryGetBB = entryClass.getMethod("getBB");

        Class<?> bbClass = Class.forName("net.shadowmage.ancientwarfare.structure.template.build.StructureBB");
        bbGetCenterX = bbClass.getMethod("getCenterX");
        bbGetCenterZ = bbClass.getMethod("getCenterZ");
    }

    private static Field accessible(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.ancientWarfare || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            RetroLocaterAPI.registerSource(new AncientWarfareCompat());
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            RetroLocater.LOGGER.warn("Unsupported Ancient Warfare 2 version, its structures are only recorded as they generate", e);
            return;
        }
        RetroLocaterConfig.disableForCompat("AncientWarfareStructure:WorldStructureGenerator");
    }

    @Override
    protected Map<String, List<BlockPos>> read(WorldServer world) throws ReflectiveOperationException {
        Object structureMap = getDataMethod.invoke(awGameData, world, structureMapClass);
        if (structureMap == null) {
            return Collections.emptyMap();
        }
        Object dimMap = mapField.get(structureMap);
        if (dimMap == null) {
            return Collections.emptyMap();
        }
        Object byDimObj = mapsByDimensionField.get(dimMap);
        if (!(byDimObj instanceof Map)) {
            return Collections.emptyMap();
        }
        Object worldMapObj = ((Map<?, ?>) byDimObj).get(world.provider.dimensionId);
        if (worldMapObj == null) {
            return Collections.emptyMap();
        }
        Object outerObj = worldMapField.get(worldMapObj);
        if (!(outerObj instanceof Map)) {
            return Collections.emptyMap();
        }
        Map<String, List<BlockPos>> result = new LinkedHashMap<>();
        for (Object innerObj : ((Map<?, ?>) outerObj).values()) {
            if (!(innerObj instanceof Map)) {
                continue;
            }
            for (Object entry : ((Map<?, ?>) innerObj).values()) {
                if (entry == null) {
                    continue;
                }
                String name = (String) entryGetName.invoke(entry);
                Object bb = entryGetBB.invoke(entry);
                if (name == null || name.trim().isEmpty() || bb == null) {
                    continue;
                }
                int x = (Integer) bbGetCenterX.invoke(bb);
                int z = (Integer) bbGetCenterZ.invoke(bb);
                result.computeIfAbsent(PREFIX + name.trim(), k -> new ArrayList<>()).add(new BlockPos(x, 64, z));
            }
        }
        return result.isEmpty() ? Collections.emptyMap() : result;
    }

}
