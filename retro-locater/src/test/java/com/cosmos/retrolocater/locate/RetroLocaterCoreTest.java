package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.compat.prediction.ForgeChunkRandom;
import com.cosmos.retrolocater.compat.prediction.Prediction;
import com.cosmos.retrolocater.compat.prediction.ReplayRandom;
import com.cosmos.retrolocater.util.ChunkKey;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetroLocaterCoreTest {

    @Test
    void blockPosRoundTripIncludingNegatives() {
        int[][] samples = {
                {0, 0, 0},
                {12345, 64, -67890},
                {-29999999, 255, 29999999},
                {-1, 128, -1}
        };
        for (int[] s : samples) {
            BlockPos pos = new BlockPos(s[0], s[1], s[2]);
            assertEquals(pos, BlockPos.fromLong(pos.toLong()));
        }
    }

    @Test
    void chunkKeyRoundTrip() {
        long key = ChunkKey.asLong(-42, 1337);
        assertEquals(-42, ChunkKey.x(key));
        assertEquals(1337, ChunkKey.z(key));
    }

    @Test
    void structureQueryMatching() {
        StructureQuery plain = StructureQuery.parse("village");
        assertTrue(plain.matches("minecraft:Village"));
        assertFalse(plain.matches("minecraft:Stronghold"));

        StructureQuery glob = StructureQuery.parse("thaumcraft:*ring*");
        assertTrue(glob.matches("thaumcraft:WorldGenEldritchRing"));
        assertFalse(glob.matches("minecraft:WorldGenEldritchRing"));
    }

    @Test
    void biomeLocatorFindsNearestAndSkipsExcludedRegion() {
        // Two 1-cell biome patches: one at cell (4, 0) -> x=18, z=2; another at cell (40, 0) -> x=162, z=2
        BiomeLocator.TileSampler sampler = (cellX0, cellZ0, matches) -> {
            for (int i = 0; i < matches.length; i++) {
                int cx = cellX0 + (i & 63);
                int cz = cellZ0 + (i >> 6);
                matches[i] = (cz == 0 && (cx == 4 || cx == 40));
            }
        };

        int[] first = BiomeLocator.locateCell(sampler, BlockPos.ORIGIN, 512, Collections.emptyList(), 0, 0);
        assertNotNull(first);
        assertEquals(4, first[0]);
        assertEquals(0, first[1]);

        int[] second = BiomeLocator.locateCell(sampler, BlockPos.ORIGIN, 512,
                Collections.singletonList(new BlockPos(18, 64, 2)), 32, 64);
        assertNotNull(second);
        assertEquals(40, second[0]);
        assertEquals(0, second[1]);
    }

    @Test
    void replayRandomMatchesJavaUtilRandom() {
        long seed = 0x5EED1710CAFEBABEL;
        Random expected = new Random(seed);
        ReplayRandom actual = new ReplayRandom(seed);
        for (int i = 0; i < 64; i++) {
            assertEquals(expected.nextInt(), actual.nextInt());
            assertEquals(expected.nextInt(100), actual.nextInt(100));
            assertEquals(expected.nextInt(16), actual.nextInt(16));
            assertEquals(expected.nextLong(), actual.nextLong());
            assertEquals(expected.nextBoolean(), actual.nextBoolean());
            assertEquals(expected.nextDouble(), actual.nextDouble(), 0.0);
            assertEquals(expected.nextFloat(), actual.nextFloat(), 0.0f);
        }
    }

    @Test
    void forgeChunkRandomMatchesGameRegistryFormula() {
        long worldSeed = -492817263544332211L;
        int chunkX = -17;
        int chunkZ = 29;
        Random expected = new Random(worldSeed);
        long xSeed = expected.nextLong() >> 2 + 1L;
        long zSeed = expected.nextLong() >> 2 + 1L;
        long chunkSeed = (xSeed * chunkX + zSeed * chunkZ) ^ worldSeed;
        expected.setSeed(chunkSeed);

        ReplayRandom actual = ForgeChunkRandom.forChunk(worldSeed, chunkX, chunkZ);
        for (int i = 0; i < 16; i++) {
            assertEquals(expected.nextInt(1000), actual.nextInt(1000));
        }
    }

    @Test
    void predictionAnchorAndSearchPolicyModeResolution() {
        assertEquals(null, Prediction.NONE.getPosition());
        assertFalse(Prediction.NONE.isUnknown());
        assertTrue(Prediction.UNKNOWN.isUnknown());

        Prediction single = Prediction.at(new BlockPos(120, 64, -80));
        assertEquals(new BlockPos(120, 64, -80), single.getPosition());
        assertEquals(new BlockPos(120, 64, -80), single.getAnchor());

        assertEquals(SearchMode.PREDICT, SearchPolicy.forTier(SearchMode.DEFAULT, Reliability.EXACT));
        assertEquals(SearchMode.GENERATED, SearchPolicy.forTier(SearchMode.GENERATED, Reliability.HIGH));
        assertEquals(SearchMode.CONFIRM, SearchPolicy.forTier(SearchMode.CONFIRM, Reliability.MEDIUM));
    }

}
