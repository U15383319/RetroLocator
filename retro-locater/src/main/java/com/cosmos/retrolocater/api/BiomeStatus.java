package com.cosmos.retrolocater.api;

/**
 * What is known about a biome {@link RetroLocaterAPI#listBiomes} gives for a dimension, see
 * {@link RetroLocaterAPI#biomeStatus}.
 */
public enum BiomeStatus {

    /**
     * Known to be in this dimension: the one biome of a single-biome dimension, or a biome the table places here
     */
    CONFIRMED,
    /**
     * Listed only because it isn't known which dimension the biome belongs to. In a mod dimension the table doesn't
     * know, every biome is.
     */
    UNCONFIRMED,
    /**
     * Registered and belonging here, but never placed by the dimension's biome map, so a search never finds it
     */
    NEVER_GENERATES,
    /**
     * Generated here, but not where a search from the seed looks (underground), so a search never finds it
     */
    UNLOCATABLE

}
