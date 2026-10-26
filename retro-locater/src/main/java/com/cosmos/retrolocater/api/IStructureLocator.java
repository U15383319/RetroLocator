package com.cosmos.retrolocater.api;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;

/**
 * Finds the nearest instance of one structure. Register with {@link RetroLocaterAPI#registerLocator}.
 */
@FunctionalInterface
public interface IStructureLocator {

    /**
     * @param world          the world /locate was run in
     * @param origin         where the search starts
     * @param findUnexplored whether structures in ungenerated chunks should be preferred (vanilla passes false for /locate)
     * @return the structure position, or null if there is none
     */
    @Nullable
    BlockPos locate(WorldServer world, BlockPos origin, boolean findUnexplored);

    /**
     * Whether the structure can generate in this world at all, e.g. given its dimension and the mod's config.
     * Structure lists and /locate leave it out where it can't.
     */
    default boolean canGenerateIn(WorldServer world) {
        return true;
    }

}
