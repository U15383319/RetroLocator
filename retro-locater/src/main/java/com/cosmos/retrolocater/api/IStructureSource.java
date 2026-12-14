package com.cosmos.retrolocater.api;

import net.minecraft.world.WorldServer;

import java.util.function.Consumer;
import java.util.function.Predicate;

public interface IStructureSource {

    default String getName() {
        return getClass().getSimpleName();
    }

    default boolean findsUnexplored() {
        return false;
    }

    default Reliability reliability(WorldServer world) {
        return Reliability.EXACT;
    }

    void collectIds(WorldServer world, Consumer<String> ids);

    void locate(WorldServer world, Predicate<String> matches, BlockPos origin, boolean findUnexplored, Consumer<BlockPos> candidates);

}
