package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.BlockPos;
import net.minecraft.world.ChunkCoordIntPair;

import javax.annotation.Nullable;

/**
 * What a predictor says about one chunk: nothing generates there, the structure generates at a position,
 * or it can't tell (depends on terrain).
 */
public final class Prediction {

    public static final Prediction NONE = new Prediction(null, null, false, null);
    public static final Prediction UNKNOWN = new Prediction(null, null, true, null);

    @Nullable
    private final BlockPos position;
    @Nullable
    private final BlockPos anchor;
    private final boolean unknown;
    @Nullable
    private final ChunkCoordIntPair chunk;

    private Prediction(@Nullable BlockPos position, @Nullable BlockPos anchor, boolean unknown, @Nullable ChunkCoordIntPair chunk) {
        this.position = position;
        this.anchor = anchor;
        this.unknown = unknown;
        this.chunk = chunk;
    }

    public static Prediction at(BlockPos position) {
        return new Prediction(position, position, false, null);
    }

    public static Prediction near(BlockPos position, BlockPos anchor) {
        return new Prediction(position, anchor, false, null);
    }

    Prediction inChunk(int chunkX, int chunkZ) {
        return position == null ? this : new Prediction(position, anchor, unknown, new ChunkCoordIntPair(chunkX, chunkZ));
    }

    @Nullable
    public BlockPos getPosition() {
        return position;
    }

    @Nullable
    public BlockPos getAnchor() {
        return anchor;
    }

    public ChunkCoordIntPair getChunk() {
        return chunk != null ? chunk : new ChunkCoordIntPair(anchor.getX() >> 4, anchor.getZ() >> 4);
    }

    public boolean isUnknown() {
        return unknown;
    }

}
