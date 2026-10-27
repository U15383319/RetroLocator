package com.cosmos.retrolocater.api;

import javax.annotation.Nullable;

/**
 * How far a predicted structure can be trusted: the tier it was rated in testing, and whether the mod loaded now is
 * the version that was tested. Predictions keep working for other versions, but nothing is known about them then.
 */
public final class PredictionReliability {

    private final Reliability rated;
    private final boolean dependsOnExploration;
    private final String modName;
    @Nullable
    private final String testedVersion;
    @Nullable
    private final String loadedVersion;
    private final boolean sameLogic;

    public PredictionReliability(Reliability rated, boolean dependsOnExploration, String modName, @Nullable String testedVersion,
                                 @Nullable String loadedVersion) {
        this(rated, dependsOnExploration, modName, testedVersion, loadedVersion, false);
    }

    /**
     * @param sameLogic whether the loaded version decides where the structure goes exactly as the tested one did
     */
    public PredictionReliability(Reliability rated, boolean dependsOnExploration, String modName, @Nullable String testedVersion,
                                 @Nullable String loadedVersion, boolean sameLogic) {
        this.rated = rated;
        this.dependsOnExploration = dependsOnExploration;
        this.modName = modName;
        this.testedVersion = testedVersion;
        this.loadedVersion = loadedVersion;
        this.sameLogic = sameLogic;
    }

    /**
     * The tier to show: the rated one, or unknown for another version of the mod unless it decides the same way
     */
    public Reliability getReliability() {
        return versionDiffers() && !sameLogic ? Reliability.UNKNOWN : rated;
    }

    /**
     * The tier from testing, whatever version is loaded
     */
    public Reliability getRatedReliability() {
        return rated;
    }

    /**
     * Whether the loaded version of the mod is not the one the prediction was tested with
     */
    public boolean versionDiffers() {
        return testedVersion != null && loadedVersion != null && !testedVersion.equals(loadedVersion);
    }

    /**
     * Whether the loaded version, though not the tested one, decides where the structure goes exactly as the
     * tested version did, so the rated tier still holds
     */
    public boolean hasSameLogic() {
        return versionDiffers() && sameLogic;
    }

    /**
     * Whether how often it is really there depends on the order chunks generate in, i.e. on how the world is
     * explored (e.g. structures that wait for their neighbouring chunks)
     */
    public boolean dependsOnExploration() {
        return dependsOnExploration;
    }

    /**
     * The mod whose structure it is, by name
     */
    public String getModName() {
        return modName;
    }

    @Nullable
    public String getTestedVersion() {
        return testedVersion;
    }

    @Nullable
    public String getLoadedVersion() {
        return loadedVersion;
    }

}
