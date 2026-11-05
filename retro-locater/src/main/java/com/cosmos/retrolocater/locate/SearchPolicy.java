package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.SearchMode;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.function.Supplier;

/**
 * The mode of the search running on this thread, which decides for each reliability tier whether structures found
 * from the seed are handed out, confirmed by generating, or only found where they already generated. Searches
 * outside {@link #during} (other mods asking World#findNearestStructure, ender eyes) go as the server is set up.
 */
public final class SearchPolicy {

    private static final ThreadLocal<SearchMode> CURRENT = ThreadLocal.withInitial(() -> SearchMode.DEFAULT);

    private SearchPolicy() {
    }

    /**
     * Runs a search in a mode
     */
    public static <T> T during(SearchMode mode, Supplier<T> search) {
        SearchMode outer = CURRENT.get();
        CURRENT.set(mode);
        try {
            return search.get();
        } finally {
            CURRENT.set(outer);
        }
    }

    /**
     * What the running search does with a structure of this tier: PREDICT, CONFIRM or GENERATED
     */
    public static SearchMode forTier(Reliability tier) {
        return forTier(CURRENT.get(), tier);
    }

    public static SearchMode forTier(SearchMode mode, Reliability tier) {
        return mode.forTier(tier, RetroLocaterConfig.compat.searchByReliability.of(tier));
    }

    /**
     * Whether the running search only takes exact positions (vanilla's structures, planned dungeons...) where
     * they already generated
     */
    public static boolean exactOnlyGenerated() {
        return forTier(Reliability.EXACT) == SearchMode.GENERATED;
    }

    /**
     * Whether a position from the seed may be handed out by the running search: anywhere, or only where its chunk
     * already generated
     */
    public static boolean allowsExact(World world, BlockPos position) {
        return allows(Reliability.EXACT, world, position);
    }

    /**
     * The same for a position of this tier
     */
    public static boolean allows(Reliability tier, World world, BlockPos position) {
        return forTier(tier) != SearchMode.GENERATED || world.isChunkGeneratedAt(position.getX() >> 4, position.getZ() >> 4);
    }

}
