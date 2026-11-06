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

    /**
     * "modid:name", what /locate structure accepts
     */
    public String getId() {
        return id;
    }

    /**
     * Where Retro Locator Almanac knows it from: {@link RetroLocaterAPI#SOURCE_PREDICTED}, "recorded xN" or the name of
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

    /**
     * Whether a search in this mode finds it in chunks that were never generated: it is computed from the seed and
     * the mode doesn't keep its tier to what already generated
     */
    public boolean canFindUnexplored(SearchMode mode) {
        return canFindUnexplored() && reliability != null
                && RetroLocaterAPI.searchModeFor(mode, reliability.getReliability()) != SearchMode.GENERATED;
    }

    /**
     * For structures computed from the seed: how far their positions can be trusted, {@link Reliability#EXACT} for
     * vanilla's and the others that are always there. Null for structures only known where they generated.
     */
    @Nullable
    public PredictionReliability getReliability() {
        return reliability;
    }

}
