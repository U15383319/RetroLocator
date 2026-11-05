package com.cosmos.retrolocater.util;

import net.minecraft.util.math.ChunkPos;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Per-chunk answers that never change within a world, in regions of 32 by 32 chunks. Nearly every chunk has the
 * same "nothing here" answer, so a region only keeps which of its chunks were answered and the few other answers.
 * The least recently used regions are dropped past the limit.
 */
public final class ChunkCache<T> {

    private final T empty;
    private final LinkedHashMap<Long, Region<T>> regions;

    public ChunkCache(T empty, int maxRegions) {
        this.empty = empty;
        regions = new LinkedHashMap<Long, Region<T>>(16, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, Region<T>> eldest) {
                return size() > maxRegions;
            }
        };
    }

    @Nullable
    public synchronized T get(int chunkX, int chunkZ) {
        Region<T> region = regions.get(ChunkPos.asLong(chunkX >> 5, chunkZ >> 5));
        return region == null ? null : region.get(index(chunkX, chunkZ), empty);
    }

    public synchronized void put(int chunkX, int chunkZ, T value) {
        regions.computeIfAbsent(ChunkPos.asLong(chunkX >> 5, chunkZ >> 5), k -> new Region<>()).put(index(chunkX, chunkZ), value, empty);
    }

    private static int index(int chunkX, int chunkZ) {
        return (chunkX & 31) << 5 | chunkZ & 31;
    }

    private static final class Region<T> {

        private final long[] answered = new long[1024 / 64];
        @Nullable
        private Map<Integer, T> others;

        @Nullable
        T get(int index, T empty) {
            if ((answered[index >> 6] & 1L << index) == 0) {
                return null;
            }
            T value = others == null ? null : others.get(index);
            return value == null ? empty : value;
        }

        void put(int index, T value, T empty) {
            answered[index >> 6] |= 1L << index;
            if (value != empty) {
                if (others == null) {
                    others = new HashMap<>();
                }
                others.put(index, value);
            }
        }

    }

}
