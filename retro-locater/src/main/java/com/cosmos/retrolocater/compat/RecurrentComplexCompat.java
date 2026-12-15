package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.IStructureSource;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraftforge.fml.common.Loader;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Recurrent Complex generates every structure from two terrain event handlers in its own file format, so the
 * generic detection can only call them "reccomplex:RCForgeEventHandler". But Recurrent Complex keeps its own
 * record of every structure it generated (WorldStructureGenerationData, per dimension), with the structure id and
 * bounding box. Reading that gives "reccomplex:&lt;structure&gt;" ids, and also covers structures generated before
 * Retro Locator Almanac was installed.
 * <p>
 * Everything goes through reflection, so there is no build dependency on Recurrent Complex, and a version with
 * different internals only turns this off with a warning.
 */
public final class RecurrentComplexCompat implements IStructureSource {

    private static final String MOD_ID = "reccomplex";
    private static final String PACKAGE = "ivorius.reccomplex.world.gen.feature.";

    private static RecurrentComplexCompat instance;

    private final Method getGenerationData;
    private final Field instanceMap;
    private final Method getBoundingBox;
    private final Object structureRegistry;
    private final Method getStructure;
    private final Method getGenerationTypes;
    private final Class<?> generationTypeClass;
    private final List<Class<?>> decorationTypes = new ArrayList<>();
    private final Map<String, Boolean> decorationCache = new ConcurrentHashMap<>();

    private RecurrentComplexCompat() throws ReflectiveOperationException {
        Class<?> dataClass = Class.forName(PACKAGE + "WorldStructureGenerationData");
        getGenerationData = dataClass.getMethod("get", World.class);
        // structure id -> every generated instance of it
        instanceMap = dataClass.getDeclaredField("instanceMap");
        instanceMap.setAccessible(true);
        getBoundingBox = Class.forName(PACKAGE + "WorldStructureGenerationData$Entry").getMethod("getBoundingBox");

        Class<?> registryClass = Class.forName(PACKAGE + "structure.StructureRegistry");
        structureRegistry = registryClass.getField("INSTANCE").get(null);
        getStructure = registryClass.getMethod("get", String.class);
        getGenerationTypes = Class.forName(PACKAGE + "structure.Structure").getMethod("generationTypes", Class.class);
        generationTypeClass = Class.forName(PACKAGE + "structure.generic.generation.GenerationType");
        // Trees, mushrooms...: generated as biome decoration or grown from saplings
        decorationTypes.add(Class.forName(PACKAGE + "structure.generic.generation.VanillaDecorationGeneration"));
        decorationTypes.add(Class.forName(PACKAGE + "structure.generic.generation.SaplingGeneration"));
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.recurrentComplex || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            instance = new RecurrentComplexCompat();
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            RetroLocater.LOGGER.warn("Unsupported Recurrent Complex version, its structures can only be located as reccomplex:RCForgeEventHandler etc.", e);
            return;
        }
        RetroLocaterAPI.registerSource(instance);
        // Replaced by the per-structure ids, including records from before the compat existed (and RLTweaker's wrapper)
        RetroLocaterConfig.disableForCompat(MOD_ID + ":RC*EventHandler");
        RetroLocaterConfig.disableForCompat("rltweaker:RecurrentHandler*");
        RetroLocater.LOGGER.info("Recurrent Complex structures can be located by name");
    }

    public static void clearCaches() {
        if (instance != null) {
            // Structures can be reloaded or edited between sessions
            instance.decorationCache.clear();
        }
    }

    @Override
    public String getName() {
        return "Recurrent Complex";
    }

    @Override
    public void collectIds(WorldServer world, Consumer<String> ids) {
        Multimap<String, ?> instances = instances(world);
        for (String structure : new ArrayList<>(instances.keySet())) {
            if (isListed(structure)) {
                ids.accept(StructureQuery.toId(MOD_ID, structure));
            }
        }
    }

    @Override
    public void locate(WorldServer world, Predicate<String> matches, BlockPos origin, boolean findUnexplored, Consumer<BlockPos> candidates) {
        Multimap<String, ?> instances = instances(world);
        for (String structure : new ArrayList<>(instances.keySet())) {
            if (!matches.test(StructureQuery.toId(MOD_ID, structure)) || !isListed(structure)) {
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

    private boolean isListed(String structure) {
        return RetroLocaterConfig.compat.recurrentComplexDecorations || !decorationCache.computeIfAbsent(structure, this::isDecoration);
    }

    /**
     * Whether every way the structure can generate is decoration. Structures that are no longer registered
     * (a removed structure pack) count as real structures.
     */
    private boolean isDecoration(String structure) {
        try {
            Object registered = getStructure.invoke(structureRegistry, structure);
            if (registered == null) {
                return false;
            }
            Collection<?> types = (Collection<?>) getGenerationTypes.invoke(registered, generationTypeClass);
            if (types == null || types.isEmpty()) {
                return false;
            }
            for (Object type : types) {
                if (!isDecorationType(type)) {
                    return false;
                }
            }
            return true;
        } catch (ReflectiveOperationException | ClassCastException e) {
            return false;
        }
    }

    private boolean isDecorationType(Object type) {
        for (Class<?> decoration : decorationTypes) {
            if (decoration.isInstance(type)) {
                return true;
            }
        }
        return false;
    }

}
