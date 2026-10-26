package com.cosmos.retrostructurecompass;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.translation.I18n;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Readable names for structure ids. A name comes from the lang key "structure.&lt;id&gt;" when there is one, e.g.
 * "structure.iceandfire:WorldGenFireDragonCave=Fire Dragon Cave"; resource packs can add or override them like any
 * translation. Otherwise it is derived from the id: many ids come from class names, which read better without the
 * generator vocabulary ("iceandfire:WorldGenFireDragonCave" becomes "Fire Dragon Cave").
 */
public final class StructureNames {

    public static final String KEY_PREFIX = "structure.";

    private static final Pattern GENERATOR_PREFIX = Pattern.compile("^(?:[A-Z]{1,4})?(?:WorldGen|MapGen|Gen)(?=[A-Z])");
    private static final Pattern GENERATOR_SUFFIX = Pattern.compile("(?:World)?(?:Generator|Gen|Structure|Feature)$");

    private StructureNames() {
    }

    public static String key(String id) {
        return KEY_PREFIX + id;
    }

    /**
     * The name for a message the server sends: translated by each client into its player's language when the
     * server knows the key (it reads the mods' English lang files), derived from the id otherwise
     */
    @SuppressWarnings("deprecation")
    public static ITextComponent component(String id) {
        return I18n.canTranslate(key(id)) ? new TextComponentTranslation(key(id)) : new TextComponentString(derivedName(id));
    }

    /**
     * The name read from the id alone
     */
    public static String derivedName(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        String name = path.substring(path.lastIndexOf('/') + 1);
        // Inner classes: "RuinsMod$RuinsWorldGenerator"
        name = name.substring(name.lastIndexOf('$') + 1);
        String stripped = GENERATOR_SUFFIX.matcher(GENERATOR_PREFIX.matcher(name).replaceFirst("")).replaceFirst("");
        if (!stripped.isEmpty()) {
            name = stripped;
        }
        name = name.replace('_', ' ')
                .replaceAll("(?<=[a-z0-9])(?=[A-Z])", " ")
                .replaceAll("(?<=[A-Z])(?=[A-Z][a-z])", " ")
                .replaceAll("(?<=[A-Za-z])(?=[0-9])", " ");
        StringBuilder result = new StringBuilder();
        for (String word : name.trim().split("\\s+")) {
            if (result.length() > 0) {
                result.append(' ');
            }
            result.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return result.toString();
    }

    public static String namespace(String id) {
        int colon = id.indexOf(':');
        return colon < 0 ? "minecraft" : id.substring(0, colon);
    }

}
