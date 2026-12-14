package com.cosmos.retrobiomecompass.history;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrobiomecompass.RetroBiomeCompassConfig;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Biomes each player has already visited or actively skipped in a dimension, saved in perWorldStorage.
 */
public class BiomeHistoryData extends WorldSavedData {

    public static final String NAME = "retrobiomecompass_history";

    private final Map<UUID, Map<String, List<int[]>>> history = new HashMap<>();

    public BiomeHistoryData(String name) {
        super(name);
    }

    public static BiomeHistoryData get(WorldServer world) {
        MapStorage storage = world.perWorldStorage;
        BiomeHistoryData data = (BiomeHistoryData) storage.loadData(BiomeHistoryData.class, NAME);
        if (data == null) {
            data = new BiomeHistoryData(NAME);
            storage.setData(NAME, data);
        }
        return data;
    }

    public synchronized boolean record(UUID player, String biome, BlockPos position, int dedupeRadius) {
        String key = normalize(biome);
        Map<String, List<int[]>> byBiome = history.computeIfAbsent(player, id -> new LinkedHashMap<>());
        List<int[]> entries = byBiome.computeIfAbsent(key, id -> new ArrayList<>());
        int x = position.getX();
        int z = position.getZ();
        for (int[] existing : entries) {
            if (Math.abs(existing[0] - x) <= dedupeRadius && Math.abs(existing[1] - z) <= dedupeRadius) {
                if (existing[0] != x || existing[1] != z) {
                    existing[0] = x;
                    existing[1] = z;
                    markDirty();
                }
                return false;
            }
        }
        entries.add(new int[]{x, z});
        int cap = RetroBiomeCompassConfig.history.maxEntriesPerBiome;
        if (cap > 0 && entries.size() > cap) {
            entries.subList(0, entries.size() - cap).clear();
        }
        markDirty();
        return true;
    }

    public synchronized List<BlockPos> positions(UUID player, String biome) {
        Map<String, List<int[]>> byBiome = history.get(player);
        if (byBiome == null) {
            return Collections.emptyList();
        }
        List<int[]> entries = byBiome.get(normalize(biome));
        if (entries == null || entries.isEmpty()) {
            return Collections.emptyList();
        }
        List<BlockPos> snapshot = new ArrayList<>(entries.size());
        for (int[] entry : entries) {
            snapshot.add(new BlockPos(entry[0], 0, entry[1]));
        }
        return snapshot;
    }

    public synchronized int count(UUID player, String biome) {
        Map<String, List<int[]>> byBiome = history.get(player);
        if (byBiome == null) {
            return 0;
        }
        List<int[]> entries = byBiome.get(normalize(biome));
        return entries == null ? 0 : entries.size();
    }

    public synchronized Map<String, Integer> counts(UUID player) {
        Map<String, List<int[]>> byBiome = history.get(player);
        if (byBiome == null || byBiome.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Integer> counts = new HashMap<>();
        for (Map.Entry<String, List<int[]>> entry : byBiome.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                counts.put(entry.getKey(), entry.getValue().size());
            }
        }
        return counts;
    }

    public synchronized int totalCount(UUID player) {
        Map<String, List<int[]>> byBiome = history.get(player);
        if (byBiome == null) {
            return 0;
        }
        int total = 0;
        for (List<int[]> entries : byBiome.values()) {
            total += entries.size();
        }
        return total;
    }

    public synchronized int clear(UUID player, String biome) {
        Map<String, List<int[]>> byBiome = history.get(player);
        if (byBiome == null) {
            return 0;
        }
        List<int[]> removed = byBiome.remove(normalize(biome));
        if (removed == null || removed.isEmpty()) {
            return 0;
        }
        if (byBiome.isEmpty()) {
            history.remove(player);
        }
        markDirty();
        return removed.size();
    }

    public synchronized int clearAll(UUID player) {
        Map<String, List<int[]>> removed = history.remove(player);
        if (removed == null || removed.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (List<int[]> entries : removed.values()) {
            count += entries.size();
        }
        if (count > 0) {
            markDirty();
        }
        return count;
    }

    public static String normalize(String biome) {
        return biome == null ? "" : biome.trim().toLowerCase(Locale.ROOT);
    }

    @Override
    public synchronized void readFromNBT(NBTTagCompound nbt) {
        history.clear();
        NBTTagCompound players = nbt.getCompoundTag("Players");
        for (Object uuidObj : players.func_150296_c()) {
            String uuidKey = (String) uuidObj;
            UUID player;
            try {
                player = UUID.fromString(uuidKey);
            } catch (IllegalArgumentException e) {
                continue;
            }
            NBTTagCompound biomesTag = players.getCompoundTag(uuidKey);
            Map<String, List<int[]>> byBiome = new LinkedHashMap<>();
            for (Object biomeObj : biomesTag.func_150296_c()) {
                String biomeKey = (String) biomeObj;
                int[] coords = biomesTag.getIntArray(biomeKey);
                if (coords.length < 2) {
                    continue;
                }
                List<int[]> entries = new ArrayList<>(coords.length / 2);
                for (int i = 0; i + 1 < coords.length; i += 2) {
                    entries.add(new int[]{coords[i], coords[i + 1]});
                }
                byBiome.put(normalize(biomeKey), entries);
            }
            if (!byBiome.isEmpty()) {
                history.put(player, byBiome);
            }
        }
    }

    @Override
    public synchronized void writeToNBT(NBTTagCompound nbt) {
        NBTTagCompound players = new NBTTagCompound();
        for (Map.Entry<UUID, Map<String, List<int[]>>> playerEntry : history.entrySet()) {
            NBTTagCompound biomesTag = new NBTTagCompound();
            for (Map.Entry<String, List<int[]>> biomeEntry : playerEntry.getValue().entrySet()) {
                List<int[]> entries = biomeEntry.getValue();
                if (entries.isEmpty()) {
                    continue;
                }
                int[] coords = new int[entries.size() * 2];
                for (int i = 0; i < entries.size(); i++) {
                    coords[i * 2] = entries.get(i)[0];
                    coords[i * 2 + 1] = entries.get(i)[1];
                }
                biomesTag.setTag(biomeEntry.getKey(), new NBTTagIntArray(coords));
            }
            if (!biomesTag.hasNoTags()) {
                players.setTag(playerEntry.getKey().toString(), biomesTag);
            }
        }
        nbt.setTag("Players", players);
    }

}
