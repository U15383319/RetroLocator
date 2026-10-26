package com.cosmos.retrolocater.compat.prediction;

import java.util.Random;

/**
 * The random generator Forge hands every IWorldGenerator for a chunk, see GameRegistry#generateWorld: it is
 * reseeded to the same value before each generator, so what one generator rolls never depends on the others.
 */
public final class ForgeChunkRandom {

    private ForgeChunkRandom() {
    }

    public static long chunkSeed(long worldSeed, int chunkX, int chunkZ) {
        Random random = new Random(worldSeed);
        // Copied as written in GameRegistry: '+' binds tighter than '>>', so this shifts by 3
        long xSeed = random.nextLong() >> 2 + 1L;
        long zSeed = random.nextLong() >> 2 + 1L;
        return (xSeed * chunkX + zSeed * chunkZ) ^ worldSeed;
    }

    public static ReplayRandom forChunk(long worldSeed, int chunkX, int chunkZ) {
        return new ReplayRandom(chunkSeed(worldSeed, chunkX, chunkZ));
    }

}
