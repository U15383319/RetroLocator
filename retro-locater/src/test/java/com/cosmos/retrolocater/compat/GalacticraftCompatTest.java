package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.api.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GalacticraftCompatTest {

    /**
     * Reference implementation transcribed directly from Galacticraft MapGenDungeon#canGenDungeonAtCoords.
     */
    private static boolean referenceCanGenDungeonAtCoords(long worldSeed, int dimId, int i, int j) {
        int numChunks = 44;
        int k = i;
        int l = j;
        if (i < 0) {
            i -= numChunks - 1;
        }
        if (j < 0) {
            j -= numChunks - 1;
        }
        int k1 = i / numChunks;
        int l1 = j / numChunks;
        long seed = k1 * 341873128712L + l1 * 132897987541L + worldSeed + 4291754L + dimId;
        Random rand = new Random(seed);
        k1 *= numChunks;
        l1 *= numChunks;
        k1 += rand.nextInt(numChunks);
        l1 += rand.nextInt(numChunks);
        return k == k1 && l == l1;
    }

    @Test
    void matchesReferenceAcrossPositiveAndNegativeCells() {
        long worldSeed = 123456789L;
        int[] dims = {-28, -29}; // Moon (-28), Mars (-29)
        for (int dim : dims) {
            for (int cellX = -3; cellX <= 3; cellX++) {
                for (int cellZ = -3; cellZ <= 3; cellZ++) {
                    BlockPos pos = GalacticraftCompat.dungeonInCell(worldSeed, dim, cellX, cellZ);
                    int cx = pos.getX() >> 4;
                    int cz = pos.getZ() >> 4;
                    assertEquals((cx << 4) + 8, pos.getX());
                    assertEquals((cz << 4) + 8, pos.getZ());
                    assertTrue(referenceCanGenDungeonAtCoords(worldSeed, dim, cx, cz),
                            "Predicted dungeon chunk must pass Galacticraft reference check");
                    assertTrue(GalacticraftCompat.isDungeonChunk(worldSeed, dim, cx, cz));
                    assertFalse(referenceCanGenDungeonAtCoords(worldSeed, dim, cx + 1, cz));
                }
            }
        }
    }

    @Test
    void scansEveryChunkInWindowMatchesReferenceExactly() {
        long worldSeed = -987654321L;
        int dim = -28;
        int hits = 0;
        for (int cx = -60; cx <= 60; cx++) {
            for (int cz = -60; cz <= 60; cz++) {
                boolean ref = referenceCanGenDungeonAtCoords(worldSeed, dim, cx, cz);
                boolean actual = GalacticraftCompat.isDungeonChunk(worldSeed, dim, cx, cz);
                assertEquals(ref, actual, "Mismatch at (" + cx + ", " + cz + ")");
                if (actual) {
                    hits++;
                }
            }
        }
        assertTrue(hits > 0, "Expected at least one dungeon in 121x121 chunk window");
    }

}
