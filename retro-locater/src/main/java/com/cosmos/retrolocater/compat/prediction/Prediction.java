package com.cosmos.retrolocater.compat.prediction;

import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;

/**
 * What a predictor says about one chunk: nothing generates there, the structure generates at a position, or it
 * can't tell (something before it in the same chunk depends on terrain).
 */
public final class Prediction {

    public static final Prediction NONE = new Prediction(null, null, false);
    public static final Prediction UNKNOWN = new Prediction(null, null, true);

    @Nullable
    private final BlockPos position;
    @Nullable
    private final BlockPos anchor;
    private final boolean unknown;

    private Prediction(@Nullable BlockPos position, @Nullable BlockPos anchor, boolean unknown) {
        this.position = position;
        this.anchor = anchor;
        this.unknown = unknown;
    }

    public static Prediction at(BlockPos position) {
        return new Prediction(position, position, false);
    }

    /**
     * A structure that settles somewhere around the anchor, depending on terrain: the position is the best guess,
     * the anchor is where the mod decides and what the real structure is matched against.
     */
    public static Prediction near(BlockPos position, BlockPos anchor) {
        return new Prediction(position, anchor, false);
    }

    /**
     * Only x and z are meaningful unless the predictor knows the height
     */
    @Nullable
    public BlockPos getPosition() {
        return position;
    }

    /**
     * Where the structure is decided: in the chunk that was predicted. The same as the position unless the
     * structure moves around depending on terrain.
     */
    @Nullable
    public BlockPos getAnchor() {
        return anchor;
    }

    public boolean isUnknown() {
        return unknown;
    }

}
