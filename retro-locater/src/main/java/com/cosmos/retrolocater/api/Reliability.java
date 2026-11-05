package com.cosmos.retrolocater.api;

/**
 * How often a structure found from the seed is really there once its area generates, see {@link PredictionReliability}.
 */
public enum Reliability {

    /**
     * Always there: the position follows from the seed and the config alone, never from the terrain or the order
     * chunks generate in (vanilla's structures, a mod's planned dungeons, structures on a fixed grid)
     */
    EXACT,
    /**
     * Four in five or more predictions had the structure in testing
     */
    HIGH,
    /**
     * Two in five to four in five
     */
    MEDIUM,
    /**
     * One in five to two in five: the terrain or the mod's own rules rule many predictions out
     */
    LOW,
    /**
     * Fewer than one in five: the structure needs terrain that is rarely there (a cave, lava below...), so nearly
     * every prediction is empty
     */
    VERY_LOW,
    /**
     * Not tested enough, or the mod's version differs from the tested one
     */
    UNKNOWN

}
