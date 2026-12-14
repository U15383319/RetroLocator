package com.cosmos.retrolocater.core;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads our early mixins through UniMixins/GTNHMixins and registers the 1.7.10 WorldGenerator ASM transformer.
 */
@IFMLLoadingPlugin.Name("RetroLocaterCore")
@IFMLLoadingPlugin.MCVersion("1.7.10")
@IFMLLoadingPlugin.SortingIndex(1001)
@IFMLLoadingPlugin.TransformerExclusions("com.cosmos.retrolocater.core.")
public class RetroLocaterLoadingPlugin implements IFMLLoadingPlugin, IEarlyMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.retrolocater.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        return Arrays.asList(
                "AnvilChunkLoaderAccessor",
                "EntityPlayerMPAccessor",
                "InventoryLargeChestAccessor",
                "MapGenBaseAccessor",
                "MapGenScatteredFeatureAccessor",
                "MapGenStructureAccessor",
                "MapGenVillageAccessor",
                "MixinASMEventHandler",
                "MixinChestGenHooks",
                "MixinChunk",
                "MixinChunkProviderServer",
                "MixinEntityPlayerMP",
                "MixinGameRegistry",
                "MixinMapGenStructure",
                "MixinWeightedRandomChestContent",
                "MixinWorld"
        );
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[]{WorldGeneratorTransformer.class.getName()};
    }

    @Nullable
    @Override
    public String getModContainerClass() {
        return null;
    }

    @Nullable
    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
    }

    @Nullable
    @Override
    public String getAccessTransformerClass() {
        return null;
    }

}
