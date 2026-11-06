package com.cosmos.retrolocater.api;

/**
 * How sure a located position is, see {@link RetroLocaterAPI#predictionStatus}.
 */
public enum PredictionStatus {

    /**
     * Not a seed-based prediction: a recorded structure, or vanilla's or a MapGenStructure's own reliable answer
     */
    NOT_PREDICTED,
    /**
     * Predicted from the seed in chunks that have not generated yet. The mod may still decide against it
     * (its own spacing rules, deferred structures...), so it may not exist.
     */
    UNCONFIRMED,
    /**
     * Predicted, and the structure was recorded there when the chunks generated
     */
    CONFIRMED,
    /**
     * Predicted, but the chunks generated while Retro Locator Almanac watched and the structure did not appear
     */
    CONTRADICTED

}
