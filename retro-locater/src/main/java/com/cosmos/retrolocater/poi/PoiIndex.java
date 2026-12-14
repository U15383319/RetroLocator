package com.cosmos.retrolocater.poi;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.util.ChunkKey;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.storage.MapStorage;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Points of interest per dimension in 1.7.10:
 * - nether portals (scanned once per chunk, updated on block changes)
 * - mob spawners (refreshed on chunk load/save)
 * - unopened loot chests & chest minecarts (Option A: recorded at worldgen/ChestGenHooks time, removed on open/break)
 */
public class PoiIndex extends WorldSavedData {

    public static final String NAME = "retrolocater_poi";

    private final Map<Long, Set<Long>> portals = new HashMap<>();
    private final Map<Long, Map<Long, Entry>> spawners = new HashMap<>();
    private final Map<Long, Map<Long, LootEntry>> lootContainers = new HashMap<>();
    private final Map<Long, int[]> scannedRegions = new HashMap<>();

    public PoiIndex(String name) {
        super(name);
    }

    public static PoiIndex get(World world) {
        MapStorage storage = world.perWorldStorage;
        PoiIndex index = (PoiIndex) storage.loadData(PoiIndex.class, NAME);
        if (index == null) {
            index = new PoiIndex(NAME);
            storage.setData(NAME, index);
        }
        return index;
    }

    private static long chunkOf(BlockPos pos) {
        return ChunkKey.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    public synchronized void addPortal(BlockPos pos) {
        if (portals.computeIfAbsent(chunkOf(pos), k -> new LinkedHashSet<>()).add(pos.toLong())) {
            markDirty();
        }
    }

    public synchronized void removePortal(BlockPos pos) {
        long chunk = chunkOf(pos);
        Set<Long> inChunk = portals.get(chunk);
        if (inChunk != null && inChunk.remove(pos.toLong())) {
            if (inChunk.isEmpty()) {
                portals.remove(chunk);
            }
            markDirty();
        }
    }

    public synchronized void putSpawner(BlockPos pos, Entry entry) {
        Entry previous = spawners.computeIfAbsent(chunkOf(pos), k -> new LinkedHashMap<>()).put(pos.toLong(), entry);
        if (!entry.equals(previous)) {
            markDirty();
        }
    }

    public synchronized void removeSpawner(BlockPos pos) {
        long chunk = chunkOf(pos);
        Map<Long, Entry> inChunk = spawners.get(chunk);
        if (inChunk != null && inChunk.remove(pos.toLong()) != null) {
            if (inChunk.isEmpty()) {
                spawners.remove(chunk);
            }
            markDirty();
        }
    }

    public synchronized void setSpawners(int chunkX, int chunkZ, Map<Long, Entry> found) {
        long key = ChunkKey.asLong(chunkX, chunkZ);
        Map<Long, Entry> known = spawners.get(key);
        if (found.isEmpty() ? known == null : found.equals(known)) {
            return;
        }
        if (found.isEmpty()) {
            spawners.remove(key);
        } else {
            spawners.put(key, new LinkedHashMap<>(found));
        }
        markDirty();
    }

    public synchronized void putLoot(BlockPos pos, LootEntry entry) {
        long chunk = chunkOf(pos);
        LootEntry previous = lootContainers.computeIfAbsent(chunk, k -> new LinkedHashMap<>()).put(pos.toLong(), entry);
        if (!entry.equals(previous)) {
            markDirty();
        }
    }

    public synchronized boolean hasLoot(BlockPos pos) {
        Map<Long, LootEntry> inChunk = lootContainers.get(chunkOf(pos));
        return inChunk != null && inChunk.containsKey(pos.toLong());
    }

    public synchronized void removeLoot(BlockPos pos) {
        long chunk = chunkOf(pos);
        Map<Long, LootEntry> inChunk = lootContainers.get(chunk);
        if (inChunk != null && inChunk.remove(pos.toLong()) != null) {
            if (inChunk.isEmpty()) {
                lootContainers.remove(chunk);
            }
            markDirty();
        }
    }

    public synchronized void replaceMinecartLootInChunk(int chunkX, int chunkZ, Map<Long, LootEntry> minecarts) {
        long key = ChunkKey.asLong(chunkX, chunkZ);
        Map<Long, LootEntry> existing = lootContainers.get(key);
        boolean changed = false;
        if (existing != null) {
            changed = existing.values().removeIf(entry -> entry.minecart);
            if (existing.isEmpty() && minecarts.isEmpty()) {
                lootContainers.remove(key);
            }
        }
        if (!minecarts.isEmpty()) {
            Map<Long, LootEntry> target = lootContainers.computeIfAbsent(key, k -> new LinkedHashMap<>());
            target.putAll(minecarts);
            changed = true;
        }
        if (changed) {
            markDirty();
        }
    }

    public synchronized boolean isScanned(int chunkX, int chunkZ) {
        int[] bits = scannedRegions.get(ChunkKey.asLong(chunkX >> 5, chunkZ >> 5));
        int index = (chunkX & 31) * 32 + (chunkZ & 31);
        return bits != null && (bits[index >> 5] & (1 << (index & 31))) != 0;
    }

    public synchronized void markScanned(int chunkX, int chunkZ) {
        int[] bits = scannedRegions.computeIfAbsent(ChunkKey.asLong(chunkX >> 5, chunkZ >> 5), k -> new int[32]);
        int index = (chunkX & 31) * 32 + (chunkZ & 31);
        if ((bits[index >> 5] & (1 << (index & 31))) == 0) {
            bits[index >> 5] |= 1 << (index & 31);
            markDirty();
        }
    }

    public synchronized Map<Long, Set<Long>> portalsByChunk() {
        Map<Long, Set<Long>> copy = new HashMap<>();
        portals.forEach((chunk, positions) -> copy.put(chunk, new LinkedHashSet<>(positions)));
        return copy;
    }

    public synchronized Map<Long, Map<Long, Entry>> spawnersByChunk() {
        Map<Long, Map<Long, Entry>> copy = new HashMap<>();
        spawners.forEach((chunk, positions) -> copy.put(chunk, new LinkedHashMap<>(positions)));
        return copy;
    }

    public synchronized Map<Long, Map<Long, LootEntry>> lootByChunk() {
        Map<Long, Map<Long, LootEntry>> copy = new HashMap<>();
        lootContainers.forEach((chunk, positions) -> copy.put(chunk, new LinkedHashMap<>(positions)));
        return copy;
    }

    @Override
    @SuppressWarnings("unchecked")
    public synchronized void readFromNBT(NBTTagCompound nbt) {
        portals.clear();
        int[] flat = nbt.getIntArray("portals");
        for (int i = 0; i + 2 < flat.length; i += 3) {
            BlockPos pos = new BlockPos(flat[i], flat[i + 1], flat[i + 2]);
            portals.computeIfAbsent(chunkOf(pos), k -> new LinkedHashSet<>()).add(pos.toLong());
        }
        spawners.clear();
        NBTTagList spawnerList = nbt.getTagList("spawners", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < spawnerList.tagCount(); i++) {
            NBTTagCompound tag = spawnerList.getCompoundTagAt(i);
            long pos = tag.getLong("pos");
            spawners.computeIfAbsent(chunkOf(BlockPos.fromLong(pos)), k -> new LinkedHashMap<>())
                    .put(pos, new Entry(tag.getString("type"), tag.getString("detail")));
        }
        lootContainers.clear();
        NBTTagList lootList = nbt.getTagList("lootContainers", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < lootList.tagCount(); i++) {
            NBTTagCompound tag = lootList.getCompoundTagAt(i);
            long pos = tag.getLong("pos");
            lootContainers.computeIfAbsent(chunkOf(BlockPos.fromLong(pos)), k -> new LinkedHashMap<>())
                    .put(pos, new LootEntry(tag.getString("category"), tag.getBoolean("minecart")));
        }
        scannedRegions.clear();
        NBTTagCompound scanned = nbt.getCompoundTag("scannedChunks");
        for (Object keyObj : scanned.func_150296_c()) {
            String key = (String) keyObj;
            String[] region = key.split(",");
            int[] bits = scanned.getIntArray(key);
            if (region.length == 2 && bits.length == 32) {
                scannedRegions.put(ChunkKey.asLong(Integer.parseInt(region[0]), Integer.parseInt(region[1])), bits);
            }
        }
    }

    @Override
    public synchronized void writeToNBT(NBTTagCompound compound) {
        int[] flat = new int[portals.values().stream().mapToInt(Set::size).sum() * 3];
        int i = 0;
        for (Set<Long> inChunk : portals.values()) {
            for (long packed : inChunk) {
                BlockPos pos = BlockPos.fromLong(packed);
                flat[i++] = pos.getX();
                flat[i++] = pos.getY();
                flat[i++] = pos.getZ();
            }
        }
        compound.setTag("portals", new NBTTagIntArray(flat));

        NBTTagList spawnerList = new NBTTagList();
        for (Map<Long, Entry> inChunk : spawners.values()) {
            for (Map.Entry<Long, Entry> entry : inChunk.entrySet()) {
                NBTTagCompound tag = new NBTTagCompound();
                tag.setLong("pos", entry.getKey());
                tag.setString("type", entry.getValue().type);
                tag.setString("detail", entry.getValue().detail);
                spawnerList.appendTag(tag);
            }
        }
        compound.setTag("spawners", spawnerList);

        NBTTagList lootList = new NBTTagList();
        for (Map<Long, LootEntry> inChunk : lootContainers.values()) {
            for (Map.Entry<Long, LootEntry> entry : inChunk.entrySet()) {
                NBTTagCompound tag = new NBTTagCompound();
                tag.setLong("pos", entry.getKey());
                tag.setString("category", entry.getValue().category);
                tag.setBoolean("minecart", entry.getValue().minecart);
                lootList.appendTag(tag);
            }
        }
        compound.setTag("lootContainers", lootList);

        NBTTagCompound scanned = new NBTTagCompound();
        for (Map.Entry<Long, int[]> region : scannedRegions.entrySet()) {
            int x = ChunkKey.x(region.getKey());
            int z = ChunkKey.z(region.getKey());
            scanned.setTag(x + "," + z, new NBTTagIntArray(region.getValue().clone()));
        }
        compound.setTag("scannedChunks", scanned);
    }

    public static final class Entry {

        public final String type;
        public final String detail;

        public Entry(String type, @Nullable String detail) {
            this.type = type;
            this.detail = detail == null ? "" : detail;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Entry && type.equals(((Entry) other).type) && detail.equals(((Entry) other).detail);
        }

        @Override
        public int hashCode() {
            return Objects.hash(type, detail);
        }

    }

    public static final class LootEntry {

        public final String category;
        public final boolean minecart;

        public LootEntry(@Nullable String category, boolean minecart) {
            this.category = category == null ? "" : category;
            this.minecart = minecart;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof LootEntry && minecart == ((LootEntry) other).minecart && category.equals(((LootEntry) other).category);
        }

        @Override
        public int hashCode() {
            return Objects.hash(category, minecart);
        }

    }

}
