package com.cosmos.retrolocater.record;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.locate.NearestResult;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.util.ChunkKey;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.storage.MapStorage;
import net.minecraftforge.common.util.Constants;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Structures recorded while they generated, per dimension.
 */
public class StructureRecordData extends WorldSavedData {

    public static final String NAME = "retrolocater_structures";

    private static final int MERGE_MARGIN = 8;
    private static final int REGION_SHIFT = 9;

    private final Map<String, Map<Long, int[]>> records = new HashMap<>();
    private final Set<String> mapGenClasses = new LinkedHashSet<>();
    private final Map<Long, int[]> watchedRegions = new HashMap<>();
    private final Map<String, Map<Long, List<int[]>>> centresByRegion = new HashMap<>();

    public StructureRecordData(String name) {
        super(name);
    }

    public static StructureRecordData get(World world) {
        MapStorage storage = world.perWorldStorage;
        StructureRecordData data = (StructureRecordData) storage.loadData(StructureRecordData.class, NAME);
        if (data == null) {
            data = new StructureRecordData(NAME);
            storage.setData(NAME, data);
        }
        return data;
    }

    public synchronized void add(String id, StructureBoundingBox box) {
        centresByRegion.remove(id);
        Map<Long, int[]> byChunk = records.computeIfAbsent(id, k -> new LinkedHashMap<>());
        int centerChunkX = ((box.minX + box.maxX) >> 1) >> 4;
        int centerChunkZ = ((box.minZ + box.maxZ) >> 1) >> 4;
        int reach = 1 + (Math.max(box.getXSize(), box.getZSize()) >> 4);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int[] existing = byChunk.get(ChunkKey.asLong(centerChunkX + dx, centerChunkZ + dz));
                if (existing != null && near(existing, box)) {
                    expand(existing, box);
                    markDirty();
                    return;
                }
            }
        }
        long key = ChunkKey.asLong(centerChunkX, centerChunkZ);
        int[] existing = byChunk.get(key);
        if (existing != null) {
            expand(existing, box);
        } else {
            byChunk.put(key, new int[]{box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ});
        }
        markDirty();
    }

    public synchronized void markWatched(int chunkX, int chunkZ) {
        int[] bits = watchedRegions.computeIfAbsent(ChunkKey.asLong(chunkX >> 5, chunkZ >> 5), k -> new int[32]);
        int index = (chunkX & 31) * 32 + (chunkZ & 31);
        if ((bits[index >> 5] & (1 << (index & 31))) == 0) {
            bits[index >> 5] |= 1 << (index & 31);
            markDirty();
        }
    }

    public synchronized boolean isWatched(int chunkX, int chunkZ) {
        int[] bits = watchedRegions.get(ChunkKey.asLong(chunkX >> 5, chunkZ >> 5));
        int index = (chunkX & 31) * 32 + (chunkZ & 31);
        return bits != null && (bits[index >> 5] & (1 << (index & 31))) != 0;
    }

    public synchronized void addMapGenClass(String className) {
        if (mapGenClasses.add(className)) {
            markDirty();
        }
    }

    public synchronized Set<String> getMapGenClasses() {
        return new HashSet<>(mapGenClasses);
    }

    public synchronized void findNearest(StructureQuery query, NearestResult result) {
        for (Map.Entry<String, Map<Long, int[]>> entry : records.entrySet()) {
            if (!query.matches(entry.getKey()) || RetroLocaterConfig.isStructureDisabled(entry.getKey())) {
                continue;
            }
            for (int[] box : entry.getValue().values()) {
                int x = (box[0] + box[3]) >> 1;
                int z = (box[2] + box[5]) >> 1;
                if (result.distanceSq(x, z) < result.getBestDistanceSq()) {
                    result.offer(new BlockPos(x, box[1], z));
                }
            }
        }
    }

    public synchronized boolean hasRecordNear(String id, int x, int z, int distance) {
        Map<Long, List<int[]>> regions = centresByRegion.computeIfAbsent(id, this::centresByRegion);
        if (regions.isEmpty()) {
            return false;
        }
        for (int regionX = (x - distance) >> REGION_SHIFT; regionX <= (x + distance) >> REGION_SHIFT; regionX++) {
            for (int regionZ = (z - distance) >> REGION_SHIFT; regionZ <= (z + distance) >> REGION_SHIFT; regionZ++) {
                List<int[]> centres = regions.get(ChunkKey.asLong(regionX, regionZ));
                if (centres == null) {
                    continue;
                }
                for (int[] centre : centres) {
                    if (Math.abs(centre[0] - x) <= distance && Math.abs(centre[1] - z) <= distance) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private Map<Long, List<int[]>> centresByRegion(String id) {
        Map<Long, List<int[]>> regions = new HashMap<>();
        Map<Long, int[]> byChunk = records.get(id);
        if (byChunk != null) {
            for (int[] box : byChunk.values()) {
                int x = (box[0] + box[3]) >> 1;
                int z = (box[2] + box[5]) >> 1;
                regions.computeIfAbsent(ChunkKey.asLong(x >> REGION_SHIFT, z >> REGION_SHIFT), k -> new ArrayList<>()).add(new int[]{x, z});
            }
        }
        return regions;
    }

    public synchronized List<BlockPos> centersOf(String id) {
        List<BlockPos> centers = new ArrayList<>();
        Map<Long, int[]> byChunk = records.get(id);
        if (byChunk != null) {
            for (int[] box : byChunk.values()) {
                centers.add(new BlockPos((box[0] + box[3]) >> 1, box[1], (box[2] + box[5]) >> 1));
            }
        }
        return centers;
    }

    public synchronized void collectCounts(Map<String, Integer> counts) {
        for (Map.Entry<String, Map<Long, int[]>> entry : records.entrySet()) {
            if (!entry.getValue().isEmpty() && !RetroLocaterConfig.isStructureDisabled(entry.getKey())) {
                counts.merge(entry.getKey(), entry.getValue().size(), Integer::sum);
            }
        }
    }

    private static boolean near(int[] existing, StructureBoundingBox box) {
        return existing[0] - MERGE_MARGIN <= box.maxX && existing[3] + MERGE_MARGIN >= box.minX
                && existing[1] - MERGE_MARGIN <= box.maxY && existing[4] + MERGE_MARGIN >= box.minY
                && existing[2] - MERGE_MARGIN <= box.maxZ && existing[5] + MERGE_MARGIN >= box.minZ;
    }

    private static void expand(int[] existing, StructureBoundingBox box) {
        existing[0] = Math.min(existing[0], box.minX);
        existing[1] = Math.min(existing[1], box.minY);
        existing[2] = Math.min(existing[2], box.minZ);
        existing[3] = Math.max(existing[3], box.maxX);
        existing[4] = Math.max(existing[4], box.maxY);
        existing[5] = Math.max(existing[5], box.maxZ);
    }

    @Override
    @SuppressWarnings("unchecked")
    public synchronized void readFromNBT(NBTTagCompound nbt) {
        records.clear();
        centresByRegion.clear();
        NBTTagCompound structures = nbt.getCompoundTag("structures");
        for (Object keyObj : structures.func_150296_c()) {
            String id = (String) keyObj;
            int[] flat = structures.getIntArray(id);
            Map<Long, int[]> byChunk = new LinkedHashMap<>();
            for (int i = 0; i + 5 < flat.length; i += 6) {
                int[] box = new int[]{flat[i], flat[i + 1], flat[i + 2], flat[i + 3], flat[i + 4], flat[i + 5]};
                byChunk.put(ChunkKey.asLong(((box[0] + box[3]) >> 1) >> 4, ((box[2] + box[5]) >> 1) >> 4), box);
            }
            records.put(id, byChunk);
        }
        watchedRegions.clear();
        NBTTagCompound watched = nbt.getCompoundTag("watchedChunks");
        for (Object keyObj : watched.func_150296_c()) {
            String key = (String) keyObj;
            String[] region = key.split(",");
            int[] bits = watched.getIntArray(key);
            if (region.length == 2 && bits.length == 32) {
                watchedRegions.put(ChunkKey.asLong(Integer.parseInt(region[0]), Integer.parseInt(region[1])), bits);
            }
        }
        mapGenClasses.clear();
        NBTTagList classes = nbt.getTagList("mapGenClasses", Constants.NBT.TAG_STRING);
        for (int i = 0; i < classes.tagCount(); i++) {
            mapGenClasses.add(classes.getStringTagAt(i));
        }
    }

    @Override
    public synchronized void writeToNBT(NBTTagCompound compound) {
        NBTTagCompound structures = new NBTTagCompound();
        for (Map.Entry<String, Map<Long, int[]>> entry : records.entrySet()) {
            int[] flat = new int[entry.getValue().size() * 6];
            int i = 0;
            for (int[] box : entry.getValue().values()) {
                System.arraycopy(box, 0, flat, i, 6);
                i += 6;
            }
            structures.setTag(entry.getKey(), new NBTTagIntArray(flat));
        }
        compound.setTag("structures", structures);
        NBTTagList classes = new NBTTagList();
        for (String className : mapGenClasses) {
            classes.appendTag(new NBTTagString(className));
        }
        compound.setTag("mapGenClasses", classes);
        NBTTagCompound watched = new NBTTagCompound();
        for (Map.Entry<Long, int[]> region : watchedRegions.entrySet()) {
            int x = ChunkKey.x(region.getKey());
            int z = ChunkKey.z(region.getKey());
            watched.setTag(x + "," + z, new NBTTagIntArray(region.getValue().clone()));
        }
        compound.setTag("watchedChunks", watched);
    }

}
