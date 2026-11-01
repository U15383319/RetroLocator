package com.cosmos.retrolocater.compat.prediction;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

import javax.annotation.Nullable;

/**
 * What a predictor says about one chunk: nothing generates there, the structure generates at a position, or it
 * can't tell (something before it in the same chunk depends on terrain).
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
    private final ChunkPos chunk;

    private Prediction(@Nullable BlockPos position, @Nullable BlockPos anchor, boolean unknown, @Nullable ChunkPos chunk) {
        this.position = position;
        this.anchor = anchor;
        this.unknown = unknown;
        this.chunk = chunk;
    }

    public static Prediction at(BlockPos position) {
        return new Prediction(position, position, false, null);
    }

    /**
     * A structure that settles somewhere around the anchor, depending on terrain: the position is the best guess,
     * the anchor is where the mod decides and what the real structure is matched against.
     */
    public static Prediction near(BlockPos position, BlockPos anchor) {
        return new Prediction(position, anchor, false, null);
    }

    /**
     * The same prediction, made for this chunk
     */
    Prediction inChunk(int chunkX, int chunkZ) {
        return position == null ? this : new Prediction(position, anchor, unknown, new ChunkPos(chunkX, chunkZ));
    }

    /**
     * Only x and z are meaningful unless the predictor knows the height
     */
    @Nullable
    public BlockPos getPosition() {
        return position;
    }

    /**
     * Where the real structure is expected, what it is matched against. The same as the position unless the
     * structure moves around depending on terrain.
     */
    @Nullable
    public BlockPos getAnchor() {
        return anchor;
    }

    /**
     * The chunk whose decoration decides the structure. Mods usually place at chunk * 16 + 8 + random(16), so the
     * structure itself is often in the next chunk east or south, which can generate before this one.
     */
    public ChunkPos getChunk() {
        return chunk != null ? chunk : new ChunkPos(anchor.getX() >> 4, anchor.getZ() >> 4);
    }

    public boolean isUnknown() {
        return unknown;
    }

}
