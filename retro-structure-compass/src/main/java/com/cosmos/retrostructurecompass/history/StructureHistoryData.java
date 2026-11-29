package com.cosmos.retrostructurecompass.history;

import com.cosmos.retrostructurecompass.RetroStructureCompassConfig;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Structures each player has already visited or actively skipped in a dimension, saved with the dimension's data
 * (like Retro Locator Almanac's StructureRecordData). Survives deaths, restarts and crafting a new compass.
 */
public class StructureHistoryData extends WorldSavedData {

    public static final String NAME = "retrostructurecompass_history";

    /**
     * player uuid -> normalized structure id -> ordered list of {x, z}
     */
    private final Map<UUID, Map<String, List<int[]>>> history = new HashMap<>();

    public StructureHistoryData(String name) {
        super(name);
    }

    public static StructureHistoryData get(WorldServer world) {
        MapStorage storage = world.getPerWorldStorage();
        StructureHistoryData data = (StructureHistoryData) storage.getOrLoadData(StructureHistoryData.class, NAME);
        if (data == null) {
            data = new StructureHistoryData(NAME);
            storage.setData(NAME, data);
        }
        return data;
    }

    /**
     * Records a structure position for the player. If a position within {@code matchRadius} (along x and z) is
     * already recorded, updates its coordinates in place (e.g. when a predicted anchor snaps to the real centre)
     * instead of adding a duplicate.
     *
     * @return true if a new entry was added, false if an existing nearby entry was updated
     */
    public synchronized boolean record(UUID player, String structure, BlockPos position, int matchRadius) {
        String key = normalize(structure);
        Map<String, List<int[]>> byStructure = history.computeIfAbsent(player, id -> new LinkedHashMap<>());
        List<int[]> entries = byStructure.computeIfAbsent(key, id -> new ArrayList<>());
        int x = position.getX();
        int z = position.getZ();
        for (int[] existing : entries) {
            if (Math.abs(existing[0] - x) <= matchRadius && Math.abs(existing[1] - z) <= matchRadius) {
                if (existing[0] != x || existing[1] != z) {
                    existing[0] = x;
                    existing[1] = z;
                    markDirty();
                }
                return false;
            }
        }
        entries.add(new int[]{x, z});
        int cap = RetroStructureCompassConfig.history.maxEntriesPerStructure;
        if (cap > 0 && entries.size() > cap) {
            entries.subList(0, entries.size() - cap).clear();
        }
        markDirty();
        return true;
    }

    public synchronized int count(UUID player, String structure) {
        Map<String, List<int[]>> byStructure = history.get(player);
        if (byStructure == null) {
            return 0;
        }
        List<int[]> entries = byStructure.get(normalize(structure));
        return entries == null ? 0 : entries.size();
    }

    /**
     * Visited counts by normalized structure id for one player in this dimension
     */
    public synchronized Map<String, Integer> counts(UUID player) {
        Map<String, List<int[]>> byStructure = history.get(player);
        if (byStructure == null || byStructure.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Integer> counts = new HashMap<>();
        for (Map.Entry<String, List<int[]>> entry : byStructure.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                counts.put(entry.getKey(), entry.getValue().size());
            }
        }
        return counts;
    }

    public synchronized int totalCount(UUID player) {
        Map<String, List<int[]>> byStructure = history.get(player);
        if (byStructure == null) {
            return 0;
        }
        int total = 0;
        for (List<int[]> entries : byStructure.values()) {
            total += entries.size();
        }
        return total;
    }

    /**
     * Snapshot predicate matching any position within {@code matchRadius} (horizontal Chebyshev distance) of this
     * player's recorded positions for {@code structure}. Null when the player has no history for this structure.
     */
    @Nullable
    public synchronized Predicate<BlockPos> exclusionPredicate(UUID player, String structure, int matchRadius) {
        Map<String, List<int[]>> byStructure = history.get(player);
        if (byStructure == null) {
            return null;
        }
        List<int[]> entries = byStructure.get(normalize(structure));
        if (entries == null || entries.isEmpty()) {
            return null;
        }
        // Snapshot into a flat primitive array so async confirmation jobs never race with later writes
        int[] coords = new int[entries.size() * 2];
        int i = 0;
        for (int[] entry : entries) {
            coords[i++] = entry[0];
            coords[i++] = entry[1];
        }
        return pos -> matchesAny(pos, coords, matchRadius);
    }

    public static boolean matchesAny(BlockPos pos, int[] coords, int matchRadius) {
        int x = pos.getX();
        int z = pos.getZ();
        for (int i = 0; i + 1 < coords.length; i += 2) {
            if (Math.abs(coords[i] - x) <= matchRadius && Math.abs(coords[i + 1] - z) <= matchRadius) {
                return true;
            }
        }
        return false;
    }

    public synchronized int clear(UUID player, String structure) {
        Map<String, List<int[]>> byStructure = history.get(player);
        if (byStructure == null) {
            return 0;
        }
        List<int[]> removed = byStructure.remove(normalize(structure));
        if (removed == null || removed.isEmpty()) {
            return 0;
        }
        if (byStructure.isEmpty()) {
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
        int total = 0;
        for (List<int[]> entries : removed.values()) {
            total += entries.size();
        }
        if (total > 0) {
            markDirty();
        }
        return total;
    }

    public static String normalize(String structure) {
        return structure.trim().replace(' ', '_').toLowerCase(Locale.ROOT);
    }

    @Override
    public synchronized void readFromNBT(NBTTagCompound nbt) {
        history.clear();
        NBTTagCompound players = nbt.getCompoundTag("players");
        for (String uuidKey : players.getKeySet()) {
            UUID uuid;
            try {
                uuid = UUID.fromString(uuidKey);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            NBTTagCompound structures = players.getCompoundTag(uuidKey);
            Map<String, List<int[]>> byStructure = new LinkedHashMap<>();
            for (String structure : structures.getKeySet()) {
                int[] flat = structures.getIntArray(structure);
                if (flat.length < 2) {
                    continue;
                }
                List<int[]> entries = new ArrayList<>(flat.length / 2);
                for (int i = 0; i + 1 < flat.length; i += 2) {
                    entries.add(new int[]{flat[i], flat[i + 1]});
                }
                byStructure.put(normalize(structure), entries);
            }
            if (!byStructure.isEmpty()) {
                history.put(uuid, byStructure);
            }
        }
    }

    @Override
    public synchronized NBTTagCompound writeToNBT(NBTTagCompound compound) {
        NBTTagCompound players = new NBTTagCompound();
        for (Map.Entry<UUID, Map<String, List<int[]>>> playerEntry : history.entrySet()) {
            NBTTagCompound structures = new NBTTagCompound();
            for (Map.Entry<String, List<int[]>> entry : playerEntry.getValue().entrySet()) {
                List<int[]> entries = entry.getValue();
                if (entries.isEmpty()) {
                    continue;
                }
                int[] flat = new int[entries.size() * 2];
                int i = 0;
                for (int[] coords : entries) {
                    flat[i++] = coords[0];
                    flat[i++] = coords[1];
                }
                structures.setTag(entry.getKey(), new NBTTagIntArray(flat));
            }
            if (!structures.isEmpty()) {
                players.setTag(playerEntry.getKey().toString(), structures);
            }
        }
        compound.setTag("players", players);
        return compound;
    }

}
