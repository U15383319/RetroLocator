package com.cosmos.retrolocater.core;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * Registers our early mixin config with whichever 1.12.2 Mixin loader is installed (MixinBooter, FermiumBooter,
 * or MixinBootstrap + MixinCompat) without hard-linking to any loader's API, and registers the WorldGenerator
 * transformer.
 */
@IFMLLoadingPlugin.Name("RetroLocaterCore")
@IFMLLoadingPlugin.MCVersion("1.12.2")
// After FML's deobfuscation transformer, so method names are SRG names
@IFMLLoadingPlugin.SortingIndex(1001)
@IFMLLoadingPlugin.TransformerExclusions("com.cosmos.retrolocater.core.")
public class RetroLocaterLoadingPlugin implements IFMLLoadingPlugin {

    private static final String MIXIN_CONFIG = "mixins.retrolocater.json";
    private static final Logger LOGGER = LogManager.getLogger("RetroLocaterCore");

    private static boolean mixinRegistered;

    public RetroLocaterLoadingPlugin() {
        // FermiumBooter (and MixinBooter 12+, which embeds FermiumRegistryAPI) drains its early mixin queue
        // before SortingIndex(1001) coremods run injectData, so enqueue here if FermiumRegistryAPI is available.
        if (tryEnqueueFermium()) {
            mixinRegistered = true;
        }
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
        if (mixinRegistered || isMixinConfigRegistered()) {
            mixinRegistered = true;
            return;
        }
        if (tryAddSpongeMixinConfig()) {
            mixinRegistered = true;
            return;
        }
        throw new IllegalStateException(
                "Retro Locator Almanac requires a Mixin 0.8+ loader (such as MixinBooter, FermiumBooter, or MixinBootstrap + MixinCompat).");
    }

    @Nullable
    @Override
    public String getAccessTransformerClass() {
        return null;
    }

    private static boolean tryEnqueueFermium() {
        try {
            ClassLoader cl = RetroLocaterLoadingPlugin.class.getClassLoader();
            Class<?> api = Class.forName("fermiumbooter.FermiumRegistryAPI", true, cl);
            Method enqueue = api.getMethod("enqueueMixin", boolean.class, String.class);
            enqueue.invoke(null, false, MIXIN_CONFIG);
            LOGGER.info("Registered {} via FermiumRegistryAPI", MIXIN_CONFIG);
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        } catch (Throwable t) {
            LOGGER.warn("FermiumRegistryAPI was found but failed to enqueue {}; will fall back to Sponge Mixin", MIXIN_CONFIG, t);
            return false;
        }
    }

    private static boolean isMixinConfigRegistered() {
        try {
            ClassLoader cl = RetroLocaterLoadingPlugin.class.getClassLoader();
            Class<?> mixins = Class.forName("org.spongepowered.asm.mixin.Mixins", true, cl);
            Iterable<?> configs = (Iterable<?>) mixins.getMethod("getConfigs").invoke(null);
            if (configs != null) {
                for (Object config : configs) {
                    if (config != null && MIXIN_CONFIG.equals(config.getClass().getMethod("getName").invoke(config))) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean tryAddSpongeMixinConfig() {
        ClassLoader cl = RetroLocaterLoadingPlugin.class.getClassLoader();
        try {
            Class<?> bootstrap = Class.forName("org.spongepowered.asm.launch.MixinBootstrap", true, cl);
            bootstrap.getMethod("init").invoke(null);
        } catch (Throwable ignored) {
        }
        try {
            Class<?> mixins = Class.forName("org.spongepowered.asm.mixin.Mixins", true, cl);
            mixins.getMethod("addConfiguration", String.class).invoke(null, MIXIN_CONFIG);
            LOGGER.info("Registered {} via Sponge Mixins.addConfiguration", MIXIN_CONFIG);
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        } catch (Throwable t) {
            throw new RuntimeException("Failed to register " + MIXIN_CONFIG + " with Mixin", t);
        }
    }

}
