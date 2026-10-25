package com.cosmos.retrolocater.core;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import zone.rong.mixinbooter.IEarlyMixinLoader;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Loads our mixin config early enough to touch vanilla and Forge classes, and registers the WorldGenerator transformer.
 */
@IFMLLoadingPlugin.Name("RetroLocaterCore")
@IFMLLoadingPlugin.MCVersion("1.12.2")
// After FML's deobfuscation transformer, so method names are SRG names
@IFMLLoadingPlugin.SortingIndex(1001)
@IFMLLoadingPlugin.TransformerExclusions("com.cosmos.retrolocater.core.")
public class RetroLocaterLoadingPlugin implements IFMLLoadingPlugin, IEarlyMixinLoader {

    @Override
    public List<String> getMixinConfigs() {
        return Collections.singletonList("mixins.retrolocater.json");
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
