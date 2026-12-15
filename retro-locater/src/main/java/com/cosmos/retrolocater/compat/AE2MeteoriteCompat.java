package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.compat.prediction.AE2MeteoritePrediction;
import cpw.mods.fml.common.Loader;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Applied Energistics 2 (1.7.10, both classic rv2/rv3 and GTNH Unofficial):
 * Reads generated meteorite positions directly from AE2's own IWorldSpawnData (AE2/spawndata/<dim>_<rx>_<rz>.dat
 * plus GTNH SpawnData's in-memory cache for unflushed regions). Works even for meteorites generated before
 * Retro Locator Almanac was installed, and covers MeteoriteSpawn's deferred TickHandler placement.
 */
public final class AE2MeteoriteCompat extends ModRecordSource {

    private static final String MOD_ID = "appliedenergistics2";
    public static final String ID = AE2MeteoritePrediction.ID;
    @Nullable
    private static volatile AE2MeteoriteCompat instance;

    private final Method worldDataInstance;
    private final Method spawnDataMethod;
    private volatile Field spawnDirectoryField;
    @Nullable
    private volatile Field cacheField;
    private volatile boolean fieldsResolved;

    private AE2MeteoriteCompat() throws ReflectiveOperationException {
        super("Applied Energistics 2");
        Class<?> worldDataClass = Class.forName("appeng.core.worlddata.WorldData");
        worldDataInstance = worldDataClass.getMethod("instance");
        Class<?> iWorldDataClass = Class.forName("appeng.core.worlddata.IWorldData");
        spawnDataMethod = iWorldDataClass.getMethod("spawnData");
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.ae2Meteorites || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            AE2MeteoriteCompat compat = new AE2MeteoriteCompat();
            instance = compat;
            RetroLocaterAPI.registerSource(compat);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            RetroLocater.LOGGER.warn("Unsupported Applied Energistics 2 version, its meteorites are only recorded as they generate", e);
        }
    }

    private void resolveSpawnDataFields(Class<?> spawnDataClass) throws NoSuchFieldException {
        if (fieldsResolved) {
            return;
        }
        Field dir = spawnDataClass.getDeclaredField("spawnDirectory");
        dir.setAccessible(true);
        Field cache = null;
        try {
            cache = spawnDataClass.getDeclaredField("cache");
            cache.setAccessible(true);
        } catch (NoSuchFieldException ignored) {
            // Classic rv2/rv3 SpawnData writes straight to disk without an in-memory map
        }
        spawnDirectoryField = dir;
        cacheField = cache;
        fieldsResolved = true;
    }

    public static boolean hasMeteoriteNear(WorldServer world, int x, int z, int radius) {
        AE2MeteoriteCompat compat = instance;
        if (compat == null) {
            return false;
        }
        try {
            List<BlockPos> list = compat.read(world).get(ID);
            if (list == null) {
                return false;
            }
            for (BlockPos pos : list) {
                if (Math.abs(pos.getX() - x) <= radius && Math.abs(pos.getZ() - z) <= radius) {
                    return true;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
        return false;
    }

    @Override
    protected Map<String, List<BlockPos>> read(WorldServer world) throws ReflectiveOperationException {
        Object worldData = worldDataInstance.invoke(null);
        if (worldData == null) {
            return Collections.emptyMap();
        }
        Object spawnData = spawnDataMethod.invoke(worldData);
        if (spawnData == null) {
            return Collections.emptyMap();
        }
        resolveSpawnDataFields(spawnData.getClass());

        String prefix = world.provider.dimensionId + "_";
        Map<String, NBTTagCompound> regions = new HashMap<>();

        Field cache = cacheField;
        if (cache != null) {
            synchronized (spawnData.getClass()) {
                Object mapObj = cache.get(spawnData);
                if (mapObj instanceof Map) {
                    for (Map.Entry<?, ?> entry : ((Map<?, ?>) mapObj).entrySet()) {
                        if (entry.getKey() instanceof String && entry.getValue() instanceof NBTTagCompound) {
                            String name = (String) entry.getKey();
                            if (name.startsWith(prefix) && name.endsWith(".dat")) {
                                regions.put(name, (NBTTagCompound) entry.getValue());
                            }
                        }
                    }
                }
            }
        }

        File spawnDir = (File) spawnDirectoryField.get(spawnData);
        if (spawnDir != null && spawnDir.isDirectory()) {
            File[] files = spawnDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    String name = file.getName();
                    if (!name.startsWith(prefix) || !name.endsWith(".dat") || regions.containsKey(name) || !file.isFile()) {
                        continue;
                    }
                    NBTTagCompound tag = readCompressed(file);
                    if (tag != null) {
                        regions.put(name, tag);
                    }
                }
            }
        }

        List<BlockPos> meteorites = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (NBTTagCompound region : regions.values()) {
            int count = region.getInteger("num");
            for (int i = 0; i < count; i++) {
                String key = String.valueOf(i);
                if (!region.hasKey(key, 10)) {
                    continue;
                }
                NBTTagCompound entry = region.getCompoundTag(key);
                int x = entry.getInteger("x");
                int y = entry.getInteger("y");
                int z = entry.getInteger("z");
                long packed = (((long) x) << 32) ^ (z & 0xffffffffL);
                if (seen.add(packed)) {
                    meteorites.add(new BlockPos(x, y, z));
                }
            }
        }
        return meteorites.isEmpty() ? Collections.emptyMap() : Collections.singletonMap(ID, meteorites);
    }

    @Nullable
    private static NBTTagCompound readCompressed(File file) {
        try (InputStream in = new FileInputStream(file)) {
            return CompressedStreamTools.readCompressed(in);
        } catch (IOException e) {
            RetroLocater.LOGGER.debug("Could not read AE2 meteorite spawn data {}", file, e);
            return null;
        }
    }

}
