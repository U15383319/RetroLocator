package com.cosmos.retrolocater.compat.prediction;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReplayRandomTest {

    private static final int[] BOUNDS = {1, 2, 3, 10, 16, 20, 100, 361, 730, 1 << 20, Integer.MAX_VALUE, (1 << 30) + 1};

    @Test
    void matchesJavaUtilRandom() {
        for (long seed : new long[]{0, 1, -1, 42, 0x123456789ABCDEFL, Long.MIN_VALUE}) {
            Random expected = new Random(seed);
            ReplayRandom actual = new ReplayRandom(seed);
            for (int i = 0; i < 10_000; i++) {
                int bound = BOUNDS[i % BOUNDS.length];
                assertEquals(expected.nextInt(bound), actual.nextInt(bound), "nextInt(" + bound + ") #" + i + " seed " + seed);
                assertEquals(expected.nextLong(), actual.nextLong());
                assertEquals(expected.nextFloat(), actual.nextFloat());
                assertEquals(expected.nextInt(), actual.nextInt());
                assertEquals(expected.nextDouble(), actual.nextDouble());
            }
        }
    }

    @Test
    void chunkRandomIsReseededPerChunk() {
        long seed = ForgeChunkRandom.chunkSeed(123456789L, -5, 17);
        Random expected = new Random(seed);
        ReplayRandom actual = ForgeChunkRandom.forChunk(123456789L, -5, 17);
        for (int i = 0; i < 100; i++) {
            assertEquals(expected.nextInt(730), actual.nextInt(730));
        }
    }

}
