package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AtomicStryker's Ruins (1.7.10, modid "AS_Ruins"):
 * Reads generated ruins directly from RuinsMod's per-dimension RuinGenerator.registeredRuins (or falls back to
 * RuinsPositionsFile.txt in the dimension save directory). Exposes each ruin under its actual template name
 * ("AS_Ruins:<TemplateName>"), including ruins generated before Retro Locator Almanac was installed.
 */
public final class RuinsCompat extends ModRecordSource {

    private static final String MOD_ID = "AS_Ruins";
    private static final String PREFIX = MOD_ID + ":";

    private final Object ruinsMod;
    private final Field generatorMapField;
    private final Method getWorldSaveDir;
    private final Field handleGeneratorField;
    private final Field registeredRuinsField;
    private final Field xMidField;
    private final Field yMidField;
    private final Field zMidField;
    private final Field nameField;

    private RuinsCompat(Object ruinsMod) throws ReflectiveOperationException {
        super("Ruins");
        this.ruinsMod = ruinsMod;
        Class<?> modClass = Class.forName("atomicstryker.ruins.common.RuinsMod");
        generatorMapField = accessible(modClass, "generatorMap");
        getWorldSaveDir = modClass.getMethod("getWorldSaveDir", World.class);

        Class<?> handleClass = Class.forName("atomicstryker.ruins.common.RuinsMod$WorldHandle");
        handleGeneratorField = accessible(handleClass, "generator");

        Class<?> generatorClass = Class.forName("atomicstryker.ruins.common.RuinGenerator");
        registeredRuinsField = accessible(generatorClass, "registeredRuins");

        Class<?> dataClass = Class.forName("atomicstryker.ruins.common.RuinData");
        xMidField = accessible(dataClass, "xMid");
        yMidField = accessible(dataClass, "yMid");
        zMidField = accessible(dataClass, "zMid");
        nameField = accessible(dataClass, "name");
    }

    private static Field accessible(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.ruins || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        ModContainer container = Loader.instance().getIndexedModList().get(MOD_ID);
        Object mod = container != null ? container.getMod() : null;
        if (mod == null) {
            return;
        }
        try {
            RetroLocaterAPI.registerSource(new RuinsCompat(mod));
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            RetroLocater.LOGGER.warn("Unsupported Ruins version, its ruins are only recorded generically as they generate", e);
            return;
        }
        RetroLocaterConfig.disableForCompat("AS_Ruins:RuinsMod$RuinsWorldGenerator");
        RetroLocaterConfig.disableForCompat("AS_Ruins:RuinsWorldGenerator");
        RetroLocaterConfig.disableForCompat("ruins:RuinsMod$RuinsWorldGenerator");
    }

    @Override
    protected Map<String, List<BlockPos>> read(WorldServer world) throws ReflectiveOperationException {
        Map<String, List<BlockPos>> result = new LinkedHashMap<>();
        Object mapObj = generatorMapField.get(ruinsMod);
        if (mapObj instanceof Map) {
            Object handle = ((Map<?, ?>) mapObj).get(world.provider.dimensionId);
            if (handle != null) {
                Object generator = handleGeneratorField.get(handle);
                if (generator != null) {
                    Object ruinsObj = registeredRuinsField.get(generator);
                    if (ruinsObj instanceof Collection) {
                        for (Object entry : new ArrayList<>((Collection<?>) ruinsObj)) {
                            String rawName = (String) nameField.get(entry);
                            String id = normalizeName(rawName);
                            if (id == null) {
                                continue;
                            }
                            BlockPos pos = new BlockPos(xMidField.getInt(entry), yMidField.getInt(entry), zMidField.getInt(entry));
                            result.computeIfAbsent(id, k -> new ArrayList<>()).add(pos);
                        }
                        return result;
                    }
                }
            }
        }
        File saveDir = (File) getWorldSaveDir.invoke(null, world);
        if (saveDir != null) {
            File file = new File(saveDir, "RuinsPositionsFile.txt");
            if (file.isFile()) {
                readPositionsFile(file, result);
            }
        }
        return result.isEmpty() ? Collections.emptyMap() : result;
    }

    @Nullable
    private static String normalizeName(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || "spawn".equalsIgnoreCase(trimmed) || "SpawnPointBlock".equalsIgnoreCase(trimmed)) {
            return null;
        }
        if (trimmed.endsWith(".tml")) {
            trimmed = trimmed.substring(0, trimmed.length() - 4);
        }
        return trimmed.isEmpty() ? null : PREFIX + trimmed;
    }

    private static void readPositionsFile(File file, Map<String, List<BlockPos>> out) {
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                // Format from RuinData#toString(): "xMin yMin zMin xMax yMax zMax name"
                String[] parts = line.split("\\s+", 7);
                if (parts.length < 7) {
                    continue;
                }
                String id = normalizeName(parts[6]);
                if (id == null) {
                    continue;
                }
                int xMin = Integer.parseInt(parts[0]);
                int yMin = Integer.parseInt(parts[1]);
                int zMin = Integer.parseInt(parts[2]);
                int xMax = Integer.parseInt(parts[3]);
                int yMax = Integer.parseInt(parts[4]);
                int zMax = Integer.parseInt(parts[5]);
                BlockPos pos = new BlockPos((xMin + xMax) / 2, (yMin + yMax) / 2, (zMin + zMax) / 2);
                out.computeIfAbsent(id, k -> new ArrayList<>()).add(pos);
            }
        } catch (IOException | NumberFormatException e) {
            RetroLocater.LOGGER.debug("Could not read Ruins positions file {}", file, e);
        }
    }

}
