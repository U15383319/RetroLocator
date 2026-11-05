package com.cosmos.retrolocater.api;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Provides any number of structures whose ids are only known at runtime, e.g. a mod's own record of the
 * structures it generated. Register with {@link RetroLocaterAPI#registerSource}.
 */
public interface IStructureSource {

    /**
     * Shown next to this source's ids in /retrolocate list
     */
    default String getName() {
        return getClass().getSimpleName();
    }

    /**
     * Whether this source also knows structures in chunks that haven't generated yet (e.g. a mod that plans its
     * structures ahead), so they are listed as findable in unexplored areas
     */
    default boolean findsUnexplored() {
        return false;
    }

    /**
     * For a source that {@link #findsUnexplored}: how sure its structures in chunks that haven't generated are to be
     * there, which decides whether searches use them (see {@link SearchMode#forTier}). Exact unless what it plans
     * can still change, e.g. with what generates meanwhile.
     */
    default Reliability reliability(WorldServer world) {
        return Reliability.EXACT;
    }

    /**
     * Ids this source can locate in the world, for tab completion.
     */
    void collectIds(WorldServer world, Consumer<String> ids);

    /**
     * Offers the positions of structures whose id passes the matcher. The nearest offer from all sources wins,
     * so a source may offer every instance it knows or only its own nearest ones.
     *
     * @param matches        whether /locate asked for a structure id
     * @param findUnexplored whether structures in ungenerated chunks should be preferred (vanilla passes false for /locate)
     */
    void locate(WorldServer world, Predicate<String> matches, BlockPos origin, boolean findUnexplored, Consumer<BlockPos> candidates);

}
