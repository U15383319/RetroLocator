package com.cosmos.retrolocater.compat.prediction;

import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;

/**
 * What a predictor says about one chunk: nothing generates there, the structure generates at a position, or it
 * can't tell (something before it in the same chunk depends on terrain).
 */
public final class Prediction {

    public static final Prediction NONE = new Prediction(null, false);
    public static final Prediction UNKNOWN = new Prediction(null, true);

    @Nullable
    private final BlockPos position;
    private final boolean unknown;

    private Prediction(@Nullable BlockPos position, boolean unknown) {
        this.position = position;
        this.unknown = unknown;
    }

    public static Prediction at(BlockPos position) {
        return new Prediction(position, false);
    }

    /**
     * Only x and z are meaningful unless the predictor knows the height
     */
    @Nullable
    public BlockPos getPosition() {
        return position;
    }

    public boolean isUnknown() {
        return unknown;
    }

}
