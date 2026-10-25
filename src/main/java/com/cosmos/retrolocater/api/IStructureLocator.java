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

}
