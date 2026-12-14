package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.util.ChunkKey;
import org.junit.jupiter.api.Test;

import java.util.Collections;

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

}
