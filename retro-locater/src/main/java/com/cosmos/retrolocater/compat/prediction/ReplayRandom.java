package com.cosmos.retrolocater.compat.prediction;

import java.util.Random;

/**
 * A java.util.Random whose state can be copied, so a prediction can look ahead at the next rolls without
 * consuming them. Uses the same generator as java.util.Random, so every method returns exactly what a
 * java.util.Random with the same seed would.
 */
public final class ReplayRandom extends Random {

    private static final long MULTIPLIER = 0x5DEECE66DL;
    private static final long ADDEND = 0xBL;
    private static final long MASK = (1L << 48) - 1;

    private long state;

    public ReplayRandom(long seed) {
        super(seed);
    }

    private ReplayRandom(ReplayRandom other) {
        super(0);
        state = other.state;
    }

    public ReplayRandom copy() {
        return new ReplayRandom(this);
    }

    /**
     * Skips one roll of nextInt with a bound that is not a power of two, which nearly always uses one step
     */
    public void skip() {
        next(31);
    }

    @Override
    public synchronized void setSeed(long seed) {
        // Called by Random's constructor too, before this class's fields are initialised
        state = (seed ^ MULTIPLIER) & MASK;
    }

    @Override
    protected int next(int bits) {
        state = (state * MULTIPLIER + ADDEND) & MASK;
        return (int) (state >>> (48 - bits));
    }

}
