package com.cosmos.retrolocater.api;

/**
 * How often a predicted structure is really there once its area generates, see {@link PredictionReliability}.
 */
public enum Reliability {

    /**
     * Four in five or more predictions had the structure in testing
     */
    HIGH,
    /**
     * Two in five to four in five
     */
    MEDIUM,
    /**
     * Fewer than two in five: the terrain or the mod's own rules rule most predictions out
     */
    LOW,
    /**
     * Not tested enough, or the mod's version differs from the tested one
     */
    UNKNOWN

}
