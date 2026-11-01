package com.cosmos.retrobiomecompass;

import com.cosmos.retrolocater.locate.BiomeLocator;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * Readable biome names. 1.12's biomes have only an English name, not a translation key, so a name comes from the
 * lang key "biome.&lt;id&gt;" when there is one ("biome.minecraft:plains=平原"; resource packs can add more), otherwise
 * from the biome's own name, with the spaces some lack put back ("ForestHills" becomes "Forest Hills").
 */
public final class BiomeNames {

    public static final String KEY_PREFIX = "biome.";

    private BiomeNames() {
    }

    public static String key(String id) {
        return KEY_PREFIX + id;
    }

    /**
     * The name for a message the server sends: translated by each client when the server knows the key, the
     * biome's own name otherwise
     */
    @SuppressWarnings("deprecation")
    public static ITextComponent component(String id) {
        return I18n.canTranslate(key(id)) ? new TextComponentTranslation(key(id)) : new TextComponentString(ownName(id));
    }

    /**
     * The biome's own (English) name, read from the registry
     */
    public static String ownName(String id) {
        Biome biome = ForgeRegistries.BIOMES.getValue(new ResourceLocation(id));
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
