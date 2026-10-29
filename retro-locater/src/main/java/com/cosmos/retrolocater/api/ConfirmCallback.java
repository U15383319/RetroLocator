package com.cosmos.retrolocater.api;

import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;

/**
 * The answer of {@link RetroLocaterAPI#locateStructureConfirmed}
 */
@FunctionalInterface
public interface ConfirmCallback {

    /**
     * @param position null if nothing was found
     * @param status   how sure the position is; still {@link PredictionStatus#UNCONFIRMED} when confirming gave up
     * @param ruledOut how many predictions had their area generated and turned out not to be there before this answer,
     *                 e.g. confirmMaxCandidates when confirming gave up and handed out the next prediction unconfirmed
     */
    void accept(@Nullable BlockPos position, PredictionStatus status, int ruledOut);

}
