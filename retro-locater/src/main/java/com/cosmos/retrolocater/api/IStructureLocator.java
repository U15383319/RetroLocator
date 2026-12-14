package com.cosmos.retrolocater.api;

import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;

@FunctionalInterface
public interface IStructureLocator {

    @Nullable
    BlockPos locate(WorldServer world, BlockPos origin, boolean findUnexplored);

    default boolean canGenerateIn(WorldServer world) {
        return true;
    }

}
