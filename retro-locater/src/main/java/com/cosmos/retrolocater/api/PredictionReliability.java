package com.cosmos.retrolocater.api;

import javax.annotation.Nullable;

public final class PredictionReliability {

    private final Reliability rated;
    private final boolean dependsOnExploration;
    private final String modName;
    @Nullable
    private final String testedVersion;
    @Nullable
    private final String loadedVersion;
    private final boolean sameLogic;

    public PredictionReliability(Reliability rated, boolean dependsOnExploration, String modName,
                                 @Nullable String testedVersion, @Nullable String loadedVersion) {
        this(rated, dependsOnExploration, modName, testedVersion, loadedVersion, false);
    }

    public PredictionReliability(Reliability rated, boolean dependsOnExploration, String modName,
                                 @Nullable String testedVersion, @Nullable String loadedVersion, boolean sameLogic) {
        this.rated = rated;
        this.dependsOnExploration = dependsOnExploration;
        this.modName = modName;
        this.testedVersion = testedVersion;
        this.loadedVersion = loadedVersion;
        this.sameLogic = sameLogic;
    }

    public Reliability getReliability() {
        return versionDiffers() && !sameLogic ? Reliability.UNKNOWN : rated;
    }

    public Reliability getRatedReliability() {
        return rated;
    }

    public boolean versionDiffers() {
        return testedVersion != null && loadedVersion != null && !testedVersion.equals(loadedVersion);
    }

    public boolean hasSameLogic() {
        return versionDiffers() && sameLogic;
    }

    public boolean dependsOnExploration() {
        return dependsOnExploration;
    }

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
