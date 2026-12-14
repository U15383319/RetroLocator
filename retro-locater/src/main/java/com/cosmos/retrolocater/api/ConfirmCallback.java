package com.cosmos.retrolocater.api;

import javax.annotation.Nullable;

@FunctionalInterface
public interface ConfirmCallback {

    void onResult(@Nullable BlockPos position, PredictionStatus status, int ruledOut);

}
