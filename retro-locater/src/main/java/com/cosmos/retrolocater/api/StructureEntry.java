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

    /**
     * Whether searches that confirm all predictions can find it in chunks that were never generated, where the
     * server lets players choose to (see {@link RetroLocaterAPI#canChooseSearchMode})
     */
    public boolean canFindUnexploredWhenConfirmingAll() {
        return sources.contains(RetroLocaterAPI.SOURCE_CONFIRM_ALL);
    }

    /**
     * For structures predicted by Retro Locater's own compat: how far the predictions can be trusted. Null for
     * everything else, including predictions of vanilla structures, which are exact.
     */
    @Nullable
    public PredictionReliability getReliability() {
        return reliability;
    }

}
