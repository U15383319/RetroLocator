package com.cosmos.retrobiomecompass;

import com.cosmos.retrolocater.locate.BiomeLocator;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;
import net.minecraft.world.biome.BiomeGenBase;

import java.util.Locale;

/**
 * Readable biome names for 1.7.10. Uses lang key "biome.&lt;id&gt;" when present, otherwise the biome's name.
 */
public final class BiomeNames {

    public static final String KEY_PREFIX = "biome.";

    private BiomeNames() {
    }

    public static String key(String id) {
        return KEY_PREFIX + id.toLowerCase(Locale.ROOT);
    }

    public static IChatComponent component(String id) {
        return StatCollector.canTranslate(key(id)) ? new ChatComponentTranslation(key(id)) : new ChatComponentText(ownName(id));
    }

    public static String ownName(String id) {
        BiomeGenBase biome = BiomeLocator.findById(id);
        String name = biome != null ? BiomeLocator.displayName(biome) : null;
        if (name == null || name.isEmpty()) {
            name = id.substring(id.indexOf(':') + 1).replace('_', ' ');
        }
        return name.replaceAll("(?<=[a-z])(?=[A-Z])", " ");
    }

    public static String namespace(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? "minecraft" : id.substring(0, colon);
    }

}
