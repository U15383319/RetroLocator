package com.cosmos.retrolocater.record;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.locate.NearestResult;
import com.cosmos.retrolocater.locate.StructureQuery;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Structures recorded while they generated, per dimension (saved in the dimension's data folder).
 * Each record is a bounding box; pieces of one structure placed near each other are merged into one box.
 */
public class StructureRecordData extends WorldSavedData {

    public static final String NAME = "retrolocater_structures";

    /**
     * Pieces closer than this (in blocks) are treated as one structure.
     */
    private static final int MERGE_MARGIN = 8;

    /**
     * id -> (chunk of the first piece -> {minX, minY, minZ, maxX, maxY, maxZ})
     */
    private final Map<String, Map<Long, int[]>> records = new HashMap<>();
    /**
     * MapGenStructure classes that generated in this dimension, see MapGenStructureTracker
     */
    private final Set<String> mapGenClasses = new LinkedHashSet<>();

    public StructureRecordData(String name) {
        super(name);
    }

    public static StructureRecordData get(World world) {
        MapStorage storage = world.getPerWorldStorage();
        StructureRecordData data = (StructureRecordData) storage.getOrLoadData(StructureRecordData.class, NAME);
        if (data == null) {
            data = new StructureRecordData(NAME);
            storage.setData(NAME, data);
        }
        return data;
    }

    public synchronized void add(String id, StructureBoundingBox box) {
        Map<Long, int[]> byChunk = records.computeIfAbsent(id, k -> new LinkedHashMap<>());
        int centerChunkX = ((box.minX + box.maxX) >> 1) >> 4;
        int centerChunkZ = ((box.minZ + box.maxZ) >> 1) >> 4;
        int reach = 1 + (Math.max(box.getXSize(), box.getZSize()) >> 4);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int[] existing = byChunk.get(ChunkPos.asLong(centerChunkX + dx, centerChunkZ + dz));
                if (existing != null && near(existing, box)) {
                    expand(existing, box);
                    markDirty();
                    return;
                }
            }
        }
        long key = ChunkPos.asLong(centerChunkX, centerChunkZ);
        int[] existing = byChunk.get(key);
        if (existing != null) {
            expand(existing, box);
        } else {
            byChunk.put(key, new int[]{box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ});
        }
        markDirty();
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

    /**
     * Recorded ids and how many instances of each are known
     */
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
    public synchronized void readFromNBT(NBTTagCompound nbt) {
        records.clear();
        NBTTagCompound structures = nbt.getCompoundTag("structures");
        for (String id : structures.getKeySet()) {
            // Flattened boxes, six ints each, keyed again by the chunk of their center
            int[] flat = structures.getIntArray(id);
            Map<Long, int[]> byChunk = new LinkedHashMap<>();
            for (int i = 0; i + 5 < flat.length; i += 6) {
                int[] box = new int[]{flat[i], flat[i + 1], flat[i + 2], flat[i + 3], flat[i + 4], flat[i + 5]};
                byChunk.put(ChunkPos.asLong(((box[0] + box[3]) >> 1) >> 4, ((box[2] + box[5]) >> 1) >> 4), box);
            }
            records.put(id, byChunk);
        }
        mapGenClasses.clear();
        NBTTagList classes = nbt.getTagList("mapGenClasses", Constants.NBT.TAG_STRING);
        for (int i = 0; i < classes.tagCount(); i++) {
            mapGenClasses.add(classes.getStringTagAt(i));
        }
    }

    @Override
    public synchronized NBTTagCompound writeToNBT(NBTTagCompound compound) {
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
        return compound;
    }

}
