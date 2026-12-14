package com.cosmos.retrolocater.compat.prediction;

import java.util.Random;

/**
 * Exact replica of FML 1.7.10 GameRegistry#generateWorld chunk seeding formula.
 */
public final class ForgeChunkRandom {

    private ForgeChunkRandom() {
    }

    public static long chunkSeed(long worldSeed, int chunkX, int chunkZ) {
        Random random = new Random(worldSeed);
        // '+' binds tighter than '>>', so '>> 2 + 1L' shifts by 3, identical to GameRegistry.java
        long xSeed = random.nextLong() >> 2 + 1L;
        long zSeed = random.nextLong() >> 2 + 1L;
        return (xSeed * chunkX + zSeed * chunkZ) ^ worldSeed;
    }

    public static ReplayRandom forChunk(long worldSeed, int chunkX, int chunkZ) {
        return new ReplayRandom(chunkSeed(worldSeed, chunkX, chunkZ));
    }

}
