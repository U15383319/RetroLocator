package com.cosmos.retrolocater.compat.prediction;

import java.util.Random;

/**
 * A java.util.Random for replaying a mod's rolls. Uses the same generator, so every method returns exactly what a
 * java.util.Random with the same seed would, but keeps its state in a plain field instead of an atomic one:
 * predictions create one or more for every chunk they look at, and never share them between threads.
 */
public final class ReplayRandom extends Random {

    private static final long MULTIPLIER = 0x5DEECE66DL;
    private static final long ADDEND = 0xBL;
    private static final long MASK = (1L << 48) - 1;

    private long state;

    public ReplayRandom(long seed) {
        super(seed);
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
