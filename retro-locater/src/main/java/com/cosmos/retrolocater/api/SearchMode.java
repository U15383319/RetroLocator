package com.cosmos.retrolocater.api;

/**
 * How one search treats structures it finds from the seed, see {@link RetroLocaterAPI#locateStructureConfirmed}.
 * Players only get to choose when the server allows it (compat.playerChoice); otherwise the server's setting applies.
 * For each reliability tier the outcome is one of PREDICT, CONFIRM or GENERATED, see {@link #forTier}.
 */
public enum SearchMode {

    /**
     * Hand out every prediction as it is, never generate anything
     */
    PREDICT,
    /**
     * Treat each prediction as the server sets up for its tier (compat.searchByReliability)
     */
    DEFAULT,
    /**
     * Generate to confirm every prediction before handing it out; exact ones need no confirming
     */
    CONFIRM,
    /**
     * Only structures that already generated, no predictions at all
     */
    GENERATED;

    /**
     * What a search in this mode does with a structure of this tier: PREDICT, CONFIRM or GENERATED
     *
     * @param serverSetting what the server sets up for the tier, used in DEFAULT searches
     */
    public SearchMode forTier(Reliability tier, SearchMode serverSetting) {
        SearchMode mode = this == DEFAULT ? serverSetting : this;
        if (mode == DEFAULT) {
            mode = PREDICT;
        }
        // An exact position is there for sure: confirming it would only generate chunks
        return mode == CONFIRM && tier == Reliability.EXACT ? PREDICT : mode;
    }

}
