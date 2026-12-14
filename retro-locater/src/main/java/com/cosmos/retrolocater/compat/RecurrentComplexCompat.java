package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.IStructureSource;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import cpw.mods.fml.common.Loader;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.StructureBoundingBox;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Recurrent Complex (1.7.10): reads generated structures by name from WorldStructureGenerationData
 * (supports both ivorius.reccomplex.worldgen.* and ivorius.reccomplex.world.gen.feature.* layouts).
 */
public final class RecurrentComplexCompat implements IStructureSource {

    private static final String MOD_ID = "reccomplex";

    private static RecurrentComplexCompat instance;

    private final Method getGenerationData;
    private final Field instanceMap;
    private final Method getBoundingBox;

    private RecurrentComplexCompat() throws ReflectiveOperationException {
        Class<?> dataClass = findClass(
                "ivorius.reccomplex.worldgen.StructureGenerationData",
                "ivorius.reccomplex.worldgen.WorldStructureGenerationData",
                "ivorius.reccomplex.world.gen.feature.WorldStructureGenerationData");
        getGenerationData = dataClass.getMethod("get", World.class);
        instanceMap = dataClass.getDeclaredField("instanceMap");
        instanceMap.setAccessible(true);
        Class<?> entryClass = Class.forName(dataClass.getName() + "$Entry");
        getBoundingBox = findMethod(entryClass, "boundingBox", "getBoundingBox");
    }

    private static Method findMethod(Class<?> clazz, String... names) throws NoSuchMethodException {
        NoSuchMethodException last = null;
        for (String name : names) {
            try {
                return clazz.getMethod(name);
            } catch (NoSuchMethodException e) {
                last = e;
            }
        }
        throw last != null ? last : new NoSuchMethodException("boundingBox");
    }

    private static Class<?> findClass(String... names) throws ClassNotFoundException {
        ClassNotFoundException last = null;
        for (String name : names) {
            try {
                return Class.forName(name);
            } catch (ClassNotFoundException e) {
                last = e;
            }
        }
        throw last != null ? last : new ClassNotFoundException("WorldStructureGenerationData");
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.recurrentComplex || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            instance = new RecurrentComplexCompat();
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            RetroLocater.LOGGER.warn("Unsupported Recurrent Complex 1.7.10 version, structures will be recorded generically", e);
            return;
        }
        RetroLocaterAPI.registerSource(instance);
        RetroLocaterConfig.disableForCompat(MOD_ID + ":RC*EventHandler");
        RetroLocater.LOGGER.info("Recurrent Complex structures can be located by name");
    }

    @Override
    public String getName() {
        return "Recurrent Complex";
    }

    @Override
    public void collectIds(WorldServer world, Consumer<String> ids) {
        Multimap<String, ?> instances = instances(world);
        for (String structure : new ArrayList<>(instances.keySet())) {
            ids.accept(StructureQuery.toId(MOD_ID, structure));
        }
    }

    @Override
    public void locate(WorldServer world, Predicate<String> matches, BlockPos origin, boolean findUnexplored, Consumer<BlockPos> candidates) {
        Multimap<String, ?> instances = instances(world);
        for (String structure : new ArrayList<>(instances.keySet())) {
            if (!matches.test(StructureQuery.toId(MOD_ID, structure))) {
                continue;
            }
            for (Object entry : new ArrayList<>(instances.get(structure))) {
                StructureBoundingBox box = boundingBox(entry);
                if (box != null) {
                    candidates.accept(new BlockPos((box.minX + box.maxX) >> 1, box.minY, (box.minZ + box.maxZ) >> 1));
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private Multimap<String, ?> instances(WorldServer world) {
        try {
            Object data = getGenerationData.invoke(null, world);
            if (data != null) {
                return (Multimap<String, ?>) instanceMap.get(data);
            }
        } catch (ReflectiveOperationException | ClassCastException e) {
            RetroLocater.LOGGER.warn("Could not read Recurrent Complex structure data", e);
        }
        return ImmutableMultimap.of();
    }

    @Nullable
    private StructureBoundingBox boundingBox(Object entry) {
        try {
            return (StructureBoundingBox) getBoundingBox.invoke(entry);
        } catch (ReflectiveOperationException | ClassCastException e) {
            return null;
        }
    }

}
