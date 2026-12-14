package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.util.ChunkStatus;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The mode and position exclusions of the search running on this thread.
 */
public final class SearchPolicy {

    private static final ThreadLocal<SearchMode> CURRENT = ThreadLocal.withInitial(() -> SearchMode.DEFAULT);
    private static final ThreadLocal<Predicate<BlockPos>> EXCLUDED = new ThreadLocal<>();

    private SearchPolicy() {
    }

    public static <T> T during(SearchMode mode, Supplier<T> search) {
        SearchMode outer = CURRENT.get();
        CURRENT.set(mode);
        try {
            return search.get();
        } finally {
            CURRENT.set(outer);
        }
    }

    public static <T> T during(SearchMode mode, @Nullable Predicate<BlockPos> excluded, Supplier<T> search) {
        SearchMode outerMode = CURRENT.get();
        Predicate<BlockPos> outerExcluded = EXCLUDED.get();
        CURRENT.set(mode);
        EXCLUDED.set(excluded);
        try {
            return search.get();
        } finally {
            CURRENT.set(outerMode);
            if (outerExcluded == null) {
                EXCLUDED.remove();
            } else {
                EXCLUDED.set(outerExcluded);
            }
        }
    }

    public static <T> T excluding(@Nullable Predicate<BlockPos> excluded, Supplier<T> search) {
        return during(CURRENT.get(), excluded, search);
    }

    public static boolean hasExclusion() {
        return EXCLUDED.get() != null;
    }

    public static boolean isExcluded(@Nullable BlockPos position) {
        Predicate<BlockPos> excluded = EXCLUDED.get();
        return position != null && excluded != null && excluded.test(position);
    }

    public static SearchMode forTier(Reliability tier) {
        return forTier(CURRENT.get(), tier);
    }

    public static SearchMode forTier(SearchMode mode, Reliability tier) {
        return mode.forTier(tier, RetroLocaterConfig.compat.searchByReliability.of(tier));
    }

    public static boolean exactOnlyGenerated() {
        return forTier(Reliability.EXACT) == SearchMode.GENERATED;
    }

    public static boolean allowsExact(World world, BlockPos position) {
        return allows(Reliability.EXACT, world, position);
    }

    public static boolean allows(Reliability tier, World world, BlockPos position) {
        return forTier(tier) != SearchMode.GENERATED || ChunkStatus.isChunkGenerated(world, position.getX() >> 4, position.getZ() >> 4);
    }

}
