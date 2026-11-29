package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.api.SearchMode;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchPolicyTest {

    @Test
    void exclusionRestoresAfterNestedScopesAndErrors() {
        assertFalse(SearchPolicy.hasExclusion());
        Predicate<BlockPos> first = pos -> pos.getX() == 100 && pos.getZ() == 200;
        Predicate<BlockPos> second = pos -> pos.getX() == 300 && pos.getZ() == 400;

        SearchPolicy.during(SearchMode.CONFIRM, first, () -> {
            assertTrue(SearchPolicy.hasExclusion());
            assertTrue(SearchPolicy.isExcluded(new BlockPos(100, 64, 200)));
            assertFalse(SearchPolicy.isExcluded(new BlockPos(300, 64, 400)));

            try {
                SearchPolicy.excluding(second, () -> {
                    assertTrue(SearchPolicy.isExcluded(new BlockPos(300, 0, 400)));
                    assertFalse(SearchPolicy.isExcluded(new BlockPos(100, 0, 200)));
                    throw new IllegalStateException("boom");
                });
            } catch (IllegalStateException expected) {
                // Verify cleanup on exception
            }

            assertTrue(SearchPolicy.isExcluded(new BlockPos(100, 0, 200)));
            assertFalse(SearchPolicy.isExcluded(new BlockPos(300, 0, 400)));
            return null;
        });

        assertFalse(SearchPolicy.hasExclusion());
        assertFalse(SearchPolicy.isExcluded(new BlockPos(100, 0, 200)));
    }

    @Test
    void nearestResultSkipsExcludedPositions() {
        BlockPos origin = new BlockPos(0, 64, 0);
        BlockPos near = new BlockPos(100, 64, 0);
        BlockPos next = new BlockPos(300, 64, 0);
        BlockPos far = new BlockPos(600, 64, 0);

        BlockPos chosen = SearchPolicy.excluding(pos -> Math.abs(pos.getX() - near.getX()) <= 32 && Math.abs(pos.getZ() - near.getZ()) <= 32, () -> {
            NearestResult result = new NearestResult(origin);
            result.offer(far);
            result.offer(near);
            result.offer(next);
            return result.get();
        });
        assertEquals(next, chosen);

        BlockPos none = SearchPolicy.excluding(pos -> true, () -> {
            NearestResult result = new NearestResult(origin);
            result.offer(near);
            result.offer(next);
            return result.get();
        });
        assertNull(none);
    }

}
