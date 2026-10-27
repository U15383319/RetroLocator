package com.cosmos.retrolocater.api;

/**
 * How one search treats predictions, see {@link RetroLocaterAPI#locateStructureConfirmed}. Players only get to
 * choose when the server allows it (compat.confirmMode = PLAYER_CHOICE); otherwise the server's setting applies.
 */
public enum SearchMode {

    /**
     * Hand out predictions as they are, never generate anything
     */
    PREDICT,
    /**
     * Generate to confirm the predictions whose reliability the server lists (compat.confirmReliabilities)
     */
    DEFAULT,
    /**
     * Generate to confirm every prediction, whatever its reliability
     */
    CONFIRM

}
