package com.cosmos.retrolocater.api;

import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.ChunkPosition;

/**
 * Immutable 3D block coordinate for Minecraft 1.7.10 (which predates vanilla's BlockPos).
 * Uses the same 26/12/26-bit long packing convention as later versions.
 */
public final class BlockPos {

    public static final BlockPos ORIGIN = new BlockPos(0, 0, 0);

    private static final int NUM_X_BITS = 26;
    private static final int NUM_Z_BITS = 26;
    private static final int NUM_Y_BITS = 12;
    private static final int Y_SHIFT = NUM_Z_BITS;
    private static final int X_SHIFT = Y_SHIFT + NUM_Y_BITS;
    private static final long X_MASK = (1L << NUM_X_BITS) - 1L;
    private static final long Y_MASK = (1L << NUM_Y_BITS) - 1L;
    private static final long Z_MASK = (1L << NUM_Z_BITS) - 1L;

    private final int x;
    private final int y;
    private final int z;

    public BlockPos(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public BlockPos(double x, double y, double z) {
        this(floor(x), floor(y), floor(z));
    }

    public static BlockPos from(ChunkCoordinates coords) {
        return new BlockPos(coords.posX, coords.posY, coords.posZ);
    }

    public static BlockPos from(ChunkPosition pos) {
        return new BlockPos(pos.chunkPosX, pos.chunkPosY, pos.chunkPosZ);
    }

    public ChunkPosition toChunkPosition() {
        return new ChunkPosition(x, y, z);
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public BlockPos add(int dx, int dy, int dz) {
        return dx == 0 && dy == 0 && dz == 0 ? this : new BlockPos(x + dx, y + dy, z + dz);
    }

    public long toLong() {
        return ((long) x & X_MASK) << X_SHIFT | ((long) y & Y_MASK) << Y_SHIFT | ((long) z & Z_MASK);
    }

    public static BlockPos fromLong(long serialized) {
        int x = (int) (serialized << (64 - X_SHIFT - NUM_X_BITS) >> (64 - NUM_X_BITS));
        int y = (int) (serialized << (64 - Y_SHIFT - NUM_Y_BITS) >> (64 - NUM_Y_BITS));
        int z = (int) (serialized << (64 - NUM_Z_BITS) >> (64 - NUM_Z_BITS));
        return new BlockPos(x, y, z);
    }

    private static int floor(double value) {
        int i = (int) value;
        return value < i ? i - 1 : i;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof BlockPos)) {
            return false;
        }
        BlockPos that = (BlockPos) other;
        return x == that.x && y == that.y && z == that.z;
    }

    @Override
    public int hashCode() {
        return (y + z * 31) * 31 + x;
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ", " + z + ")";
    }

}
