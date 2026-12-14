package com.cosmos.retrolocater.api;

public enum SearchMode {
    PREDICT,
    DEFAULT,
    CONFIRM,
    GENERATED;

    public SearchMode forTier(Reliability tier, SearchMode serverSetting) {
        SearchMode mode = this == DEFAULT ? serverSetting : this;
        if (mode == DEFAULT) {
            mode = PREDICT;
        }
        return mode == CONFIRM && tier == Reliability.EXACT ? PREDICT : mode;
    }
}
