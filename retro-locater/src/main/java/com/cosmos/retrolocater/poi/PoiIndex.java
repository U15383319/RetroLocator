package com.cosmos.retrolocater.poi;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Points of interest per dimension (saved in the dimension's data folder), like later versions': nether portal
 * blocks, blocks with a tile entity (mob spawners, Future MC's bee nests and beehives) and unopened loot containers.
 * Kept up to date as blocks change and filled from chunks as they load, so chunks from before Retro Locator Almanac was
 * installed are covered once they load again.
 */
public class PoiIndex extends WorldSavedData {

    public static final String NAME = "retrolocater_poi";

    /**
     * chunk -> portal block positions
     */
    private final Map<Long, Set<Long>> portals = new HashMap<>();
    /**
     * chunk -> (position -> what is there), for blocks with a tile entity, which every chunk load refreshes
     */
    private final Map<Long, Map<Long, Entry>> tileEntities = new HashMap<>();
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

    public synchronized void putTileEntity(BlockPos pos, Entry entry) {
        Entry previous = tileEntities.computeIfAbsent(chunkOf(pos), k -> new LinkedHashMap<>()).put(pos.toLong(), entry);
        if (!entry.equals(previous)) {
            markDirty();
        }
    }

    public synchronized void removeTileEntity(BlockPos pos) {
        Map<Long, Entry> inChunk = tileEntities.get(chunkOf(pos));
        if (inChunk != null && inChunk.remove(pos.toLong()) != null) {
            if (inChunk.isEmpty()) {
                tileEntities.remove(chunkOf(pos));
            }
            markDirty();
        }
    }

    /**
     * Replaces what is known about the tile entities of one chunk with what is there now
     */
    public synchronized void setTileEntities(int chunkX, int chunkZ, Map<Long, Entry> found) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        Map<Long, Entry> known = tileEntities.get(key);
        if (found.isEmpty() ? known == null : found.equals(known)) {
            return;
        }
        if (found.isEmpty()) {
            tileEntities.remove(key);
        } else {
            tileEntities.put(key, new LinkedHashMap<>(found));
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

    public synchronized Map<Long, Map<Long, Entry>> tileEntitiesByChunk() {
        Map<Long, Map<Long, Entry>> copy = new HashMap<>();
        tileEntities.forEach((chunk, positions) -> copy.put(chunk, new LinkedHashMap<>(positions)));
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
        tileEntities.clear();
        NBTTagList list = nbt.getTagList("tileEntities", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            long pos = tag.getLong("pos");
            Set<UUID> openers = null;
            if (tag.hasKey("openers", Constants.NBT.TAG_LIST)) {
                openers = new HashSet<>();
                NBTTagList uuids = tag.getTagList("openers", Constants.NBT.TAG_STRING);
                for (int j = 0; j < uuids.tagCount(); j++) {
                    openers.add(UUID.fromString(uuids.getStringTagAt(j)));
                }
            }
            tileEntities.computeIfAbsent(chunkOf(BlockPos.fromLong(pos)), k -> new LinkedHashMap<>())
                    .put(pos, new Entry(tag.getString("type"), tag.getString("detail"), openers));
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
        NBTTagList list = new NBTTagList();
        for (Map<Long, Entry> inChunk : tileEntities.values()) {
            for (Map.Entry<Long, Entry> entry : inChunk.entrySet()) {
                NBTTagCompound tag = new NBTTagCompound();
                tag.setLong("pos", entry.getKey());
                tag.setString("type", entry.getValue().type);
                tag.setString("detail", entry.getValue().detail);
                if (entry.getValue().openers != null) {
                    NBTTagList uuids = new NBTTagList();
                    for (UUID opener : entry.getValue().openers) {
                        uuids.appendTag(new NBTTagString(opener.toString()));
                    }
                    tag.setTag("openers", uuids);
                }
                list.appendTag(tag);
            }
        }
        compound.setTag("tileEntities", list);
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

    /**
     * A point of interest with a tile entity
     */
    public static final class Entry {

        public final String type;
        /**
         * What a spawner spawns or a loot container's loot table, "" when unknown or neither
         */
        public final String detail;
        /**
         * For Lootr's containers, the players who have opened it (each gets their own loot); null for the others
         */
        @Nullable
        public final Set<UUID> openers;

        public Entry(String type, @Nullable String detail) {
            this(type, detail, null);
        }

        public Entry(String type, @Nullable String detail, @Nullable Set<UUID> openers) {
            this.type = type;
            this.detail = detail == null ? "" : detail;
            this.openers = openers;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Entry && type.equals(((Entry) other).type) && detail.equals(((Entry) other).detail)
                    && Objects.equals(openers, ((Entry) other).openers);
        }

        @Override
        public int hashCode() {
            return (type.hashCode() * 31 + detail.hashCode()) * 31 + Objects.hashCode(openers);
        }

    }

}
