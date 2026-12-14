package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.api.BlockPos;

import javax.annotation.Nullable;

/**
 * Keeps the horizontally closest candidate offered by any structure source.
 */
public final class NearestResult {

    private final BlockPos origin;
    @Nullable
    private BlockPos best;
    private long bestDistance = Long.MAX_VALUE;

    public NearestResult(BlockPos origin) {
        this.origin = origin;
    }

    public void offer(@Nullable BlockPos pos) {
        if (pos == null || SearchPolicy.isExcluded(pos)) {
            return;
        }
        long distance = distanceSq(pos.getX(), pos.getZ());
        if (distance < bestDistance) {
            bestDistance = distance;
            best = pos;
        }
    }

    public long distanceSq(int x, int z) {
        long dx = x - origin.getX();
        long dz = z - origin.getZ();
        return dx * dx + dz * dz;
    }

    public long getBestDistanceSq() {
        return bestDistance;
    }

    @Nullable
    public BlockPos get() {
        return best;
    }

}
