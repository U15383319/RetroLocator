package com.cosmos.retrolocater.api;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;

/**
 * A structure /locate can find in a world, see {@link RetroLocaterAPI#listStructures}.
 */
public final class StructureEntry {

    private final String id;
    private final List<String> sources;
    @Nullable
    private final PredictionReliability reliability;

    public StructureEntry(String id, List<String> sources) {
        this(id, sources, null);
    }

    public StructureEntry(String id, List<String> sources, @Nullable PredictionReliability reliability) {
        this.id = id;
        this.sources = Collections.unmodifiableList(sources);
        this.reliability = reliability;
    }

    public String getId() {
        return id;
    }

    public List<String> getSources() {
        return sources;
    }

    public boolean canFindUnexplored() {
        return sources.contains(RetroLocaterAPI.SOURCE_PREDICTED);
    }

    public boolean canFindUnexplored(SearchMode mode) {
        return canFindUnexplored() && reliability != null
                && RetroLocaterAPI.searchModeFor(mode, reliability.getReliability()) != SearchMode.GENERATED;
    }

    @Nullable
    public PredictionReliability getReliability() {
        return reliability;
    }

}
