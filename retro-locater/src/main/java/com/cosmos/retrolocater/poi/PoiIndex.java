package com.cosmos.retrolocater.poi;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Nether portal blocks and mob spawners per dimension (saved in the dimension's data folder), like later versions'
 * points of interest. Kept up to date as blocks change, and filled from each chunk the first time it loads, so
 * chunks from before Retro Locater was installed are covered once they load again.
 */
public class PoiIndex extends WorldSavedData {

    public static final String NAME = "retrolocater_poi";

    /**
     * chunk -> portal block positions
     */
    private final Map<Long, Set<Long>> portals = new HashMap<>();
    /**
     * chunk -> (spawner position -> mob id, "" while unknown)
     */
    private final Map<Long, Map<Long, String>> spawners = new HashMap<>();
    /**
     * Chunks already searched for portal blocks, one bit per chunk in 32x32 regions
     */
    private final Map<Long, int[]> scannedRegions = new HashMap<>();

    public PoiIndex(String name) {
        super(name);
    }

    public static PoiIndex get(World world) {
        MapStorage storage = world.getPerWorldStorage();
        PoiIndex index = (PoiIndex) storage.getOrLoadData(PoiIndex.class, NAME);
        if (index == null) {
            index = new PoiIndex(NAME);
            storage.setData(NAME, index);
        }
        return index;
    }

    private static long chunkOf(BlockPos pos) {
        return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    public synchronized void addPortal(BlockPos pos) {
        if (portals.computeIfAbsent(chunkOf(pos), k -> new LinkedHashSet<>()).add(pos.toLong())) {
            markDirty();
        }
    }

    public synchronized void removePortal(BlockPos pos) {
        Set<Long> inChunk = portals.get(chunkOf(pos));
        if (inChunk != null && inChunk.remove(pos.toLong())) {
            if (inChunk.isEmpty()) {
                portals.remove(chunkOf(pos));
            }
            markDirty();
        }
    }

    /**
     * @param mob null when not known yet (a spawner gets its mob right after it is placed)
     */
    public synchronized void putSpawner(BlockPos pos, @Nullable String mob) {
        Map<Long, String> inChunk = spawners.computeIfAbsent(chunkOf(pos), k -> new LinkedHashMap<>());
        String value = mob == null ? "" : mob;
        String previous = inChunk.put(pos.toLong(), value);
        if (!value.equals(previous)) {
            markDirty();
        }
    }

    public synchronized void removeSpawner(BlockPos pos) {
        Map<Long, String> inChunk = spawners.get(chunkOf(pos));
        if (inChunk != null && inChunk.remove(pos.toLong()) != null) {
            if (inChunk.isEmpty()) {
                spawners.remove(chunkOf(pos));
            }
            markDirty();
        }
    }

    /**
     * Replaces what is known about the spawners of one chunk with what is there now
     */
    public synchronized void setSpawners(int chunkX, int chunkZ, Map<Long, String> found) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        Map<Long, String> known = spawners.get(key);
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

    public synchronized boolean isScanned(int chunkX, int chunkZ) {
        int[] bits = scannedRegions.get(ChunkPos.asLong(chunkX >> 5, chunkZ >> 5));
        int index = (chunkX & 31) * 32 + (chunkZ & 31);
        return bits != null && (bits[index >> 5] & (1 << (index & 31))) != 0;
    }

    public synchronized void markScanned(int chunkX, int chunkZ) {
        int[] bits = scannedRegions.computeIfAbsent(ChunkPos.asLong(chunkX >> 5, chunkZ >> 5), k -> new int[32]);
        int index = (chunkX & 31) * 32 + (chunkZ & 31);
        bits[index >> 5] |= 1 << (index & 31);
        markDirty();
    }

    public synchronized Map<Long, Set<Long>> portalsByChunk() {
        Map<Long, Set<Long>> copy = new HashMap<>();
        portals.forEach((chunk, positions) -> copy.put(chunk, new LinkedHashSet<>(positions)));
        return copy;
    }

    public synchronized Map<Long, Map<Long, String>> spawnersByChunk() {
        Map<Long, Map<Long, String>> copy = new HashMap<>();
        spawners.forEach((chunk, positions) -> copy.put(chunk, new LinkedHashMap<>(positions)));
        return copy;
    }

    @Override
    public synchronized void readFromNBT(NBTTagCompound nbt) {
        portals.clear();
        // x, y, z per portal block
        int[] flat = nbt.getIntArray("portals");
        for (int i = 0; i + 2 < flat.length; i += 3) {
            BlockPos pos = new BlockPos(flat[i], flat[i + 1], flat[i + 2]);
            portals.computeIfAbsent(chunkOf(pos), k -> new LinkedHashSet<>()).add(pos.toLong());
        }
        spawners.clear();
        NBTTagList spawnerList = nbt.getTagList("spawners", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < spawnerList.tagCount(); i++) {
            NBTTagCompound spawner = spawnerList.getCompoundTagAt(i);
            long pos = spawner.getLong("pos");
            spawners.computeIfAbsent(chunkOf(BlockPos.fromLong(pos)), k -> new LinkedHashMap<>()).put(pos, spawner.getString("mob"));
        }
        scannedRegions.clear();
        NBTTagCompound scanned = nbt.getCompoundTag("scannedChunks");
        for (String key : scanned.getKeySet()) {
            String[] region = key.split(",");
            int[] bits = scanned.getIntArray(key);
            if (region.length == 2 && bits.length == 32) {
                scannedRegions.put(ChunkPos.asLong(Integer.parseInt(region[0]), Integer.parseInt(region[1])), bits);
            }
        }
    }

    @Override
    public synchronized NBTTagCompound writeToNBT(NBTTagCompound compound) {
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
        for (Map<Long, String> inChunk : spawners.values()) {
            for (Map.Entry<Long, String> spawner : inChunk.entrySet()) {
                NBTTagCompound tag = new NBTTagCompound();
                tag.setLong("pos", spawner.getKey());
                tag.setString("mob", spawner.getValue());
                spawnerList.appendTag(tag);
            }
        }
        compound.setTag("spawners", spawnerList);
        NBTTagCompound scanned = new NBTTagCompound();
        for (Map.Entry<Long, int[]> region : scannedRegions.entrySet()) {
            // ChunkPos.asLong packs x in the low 32 bits and z in the high 32 bits
            int x = (int) (long) region.getKey();
            int z = (int) (region.getKey() >> 32);
            scanned.setTag(x + "," + z, new NBTTagIntArray(region.getValue().clone()));
        }
        compound.setTag("scannedChunks", scanned);
        return compound;
    }

}
