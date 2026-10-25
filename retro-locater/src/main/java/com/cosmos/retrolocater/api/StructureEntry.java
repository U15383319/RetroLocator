package com.cosmos.retrolocater.api;

import java.util.Collections;
import java.util.List;

/**
 * A structure /locate can find in a world, see {@link RetroLocaterAPI#listStructures}.
 */
public final class StructureEntry {

    private final String id;
    private final List<String> sources;

    public StructureEntry(String id, List<String> sources) {
        this.id = id;
        this.sources = Collections.unmodifiableList(sources);
    }

    /**
     * "modid:name", what /locate structure accepts
     */
    public String getId() {
        return id;
    }

    /**
     * Where Retro Locater knows it from: {@link RetroLocaterAPI#SOURCE_PREDICTED}, "recorded xN" or the name of
     * an {@link IStructureSource}
     */
    public List<String> getSources() {
        return sources;
    }

    /**
     * Whether its position is computed from the seed, so it can be found in chunks that were never generated.
     * Otherwise only instances that already generated are known.
     */
    public boolean canFindUnexplored() {
        return sources.contains(RetroLocaterAPI.SOURCE_PREDICTED);
    }

}
