package com.cosmos.retrolocater.util;

/**
 * Packs two 32-bit chunk/region coordinates into a single long, matching 1.12.2's ChunkPos.asLong.
 */
public final class ChunkKey {

    private ChunkKey() {
    }

    public static long asLong(int x, int z) {
        return (long) x & 0xFFFFFFFFL | ((long) z & 0xFFFFFFFFL) << 32;
    }

    public static int x(long key) {
        return (int) key;
    }

    public static int z(long key) {
        return (int) (key >> 32);
    }

}
