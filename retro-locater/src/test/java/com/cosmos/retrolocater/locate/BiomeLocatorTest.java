package com.cosmos.retrolocater.locate;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.function.BiPredicate;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BiomeLocatorTest {

    private static BiomeLocator.TileSampler fromBlockPredicate(BiPredicate<Integer, Integer> isTarget) {
        return (cellX0, cellZ0, matches) -> {
            for (int i = 0; i < 64 * 64; i++) {
                int x = ((cellX0 + (i & 63)) << 2) + 2;
                int z = ((cellZ0 + (i >> 6)) << 2) + 2;
                matches[i] = isTarget.test(x, z);
            }
        };
    }

    private static BlockPos toPos(int[] cell) {
        return new BlockPos((cell[0] << 2) + 2, 64, (cell[1] << 2) + 2);
    }

    @Test
    void skipsEntireConnectedLargePatchToFindNextPatch() {
        // Two large deserts: [200..1100] x [-200..200] and [1400..2000] x [-200..200]
        BiomeLocator.TileSampler sampler = fromBlockPredicate((x, z) ->
                Math.abs(z) <= 200 && ((x >= 200 && x <= 1100) || (x >= 1400 && x <= 2000)));

        int[] first = BiomeLocator.locateCell(sampler, BlockPos.ORIGIN, 3000, Collections.emptyList(), 256, 2048);
        assertNotNull(first);
        BlockPos firstPos = toPos(first);
        assertTrue(firstPos.getX() >= 200 && firstPos.getX() <= 210, "Expected edge of first desert, got " + firstPos);

        // Second search excludes all of the 900-block first desert and lands on the second desert at x=1400
        int[] second = BiomeLocator.locateCell(sampler, BlockPos.ORIGIN, 3000, Collections.singletonList(firstPos), 256, 2048);
        assertNotNull(second);
        BlockPos secondPos = toPos(second);
        assertTrue(secondPos.getX() >= 1400 && secondPos.getX() <= 1410, "Expected edge of second desert, got " + secondPos);

        // Third search exhausts both patches within 3000 blocks
        int[] third = BiomeLocator.locateCell(sampler, BlockPos.ORIGIN, 3000, Arrays.asList(firstPos, secondPos), 256, 2048);
        assertNull(third);
    }

    @Test
    void minSpacingSkipsThinRiverDividerWhileKeepingDistinctSmallPatches() {
        // Patch A split by a 40-block wide river at x=240..280, plus a separate small island at x=600..664
        BiomeLocator.TileSampler sampler = fromBlockPredicate((x, z) ->
                Math.abs(z) <= 64 && ((x >= 160 && x <= 240) || (x >= 280 && x <= 340) || (x >= 600 && x <= 664)));

        int[] first = BiomeLocator.locateCell(sampler, BlockPos.ORIGIN, 2000, Collections.emptyList(), 256, 2048);
        assertNotNull(first);
        BlockPos firstPos = toPos(first);
        assertTrue(firstPos.getX() >= 160 && firstPos.getX() <= 170);

        // minSpacing=256 prevents jumping right across the thin river to x=280, yet still finds the small island at x=600
        int[] second = BiomeLocator.locateCell(sampler, BlockPos.ORIGIN, 2000, Collections.singletonList(firstPos), 256, 2048);
        assertNotNull(second);
        BlockPos secondPos = toPos(second);
        assertTrue(secondPos.getX() >= 600 && secondPos.getX() <= 610, "Expected separate small patch at x=600, got " + secondPos);
    }

    @Test
    void boundsInfiniteBiomeByMaxRegionRadius() {
        // Everywhere is the target biome (e.g. endless ocean or single-biome Nether)
        BiomeLocator.TileSampler endless = fromBlockPredicate((x, z) -> true);

        int[] first = BiomeLocator.locateCell(endless, BlockPos.ORIGIN, 4000, Collections.emptyList(), 256, 1024);
        assertNotNull(first);
        BlockPos firstPos = toPos(first);

        int[] second = BiomeLocator.locateCell(endless, BlockPos.ORIGIN, 4000, Collections.singletonList(firstPos), 256, 1024);
        assertNotNull(second);
        BlockPos secondPos = toPos(second);
        double dist = Math.hypot(secondPos.getX() - firstPos.getX(), secondPos.getZ() - firstPos.getZ());
        assertTrue(dist > 1000 && dist < 1200, "Expected jump just outside maxRegionRadius=1024, got distance " + dist);
    }

    @Test
    void handlesNegativeCoordinatesAndBorderSeeds() {
        // Two patches in negative quadrants: [-900..-400] x [-600..-300] and [-1600..-1300] x [-600..-300]
        BiomeLocator.TileSampler sampler = fromBlockPredicate((x, z) ->
                z >= -600 && z <= -300 && ((x >= -900 && x <= -400) || (x >= -1600 && x <= -1300)));

        // Even if the seed is just 4 blocks outside the first patch edge, neighbor seeding floods the patch
        BlockPos slightlyOutside = new BlockPos(-396, 64, -300);
        int[] next = BiomeLocator.locateCell(sampler, new BlockPos(-350, 64, -350), 3000,
                Collections.singletonList(slightlyOutside), 128, 2048);
        assertNotNull(next);
        BlockPos nextPos = toPos(next);
        assertTrue(nextPos.getX() <= -1300 && nextPos.getX() >= -1320, "Expected second negative-quadrant patch, got " + nextPos);
    }

}
