package com.cosmos.retrostructurecompass;

import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Readable names for structure ids. A name comes from the lang key "structure.&lt;id&gt;" when there is one;
 * otherwise derived cleanly from the generator/structure id.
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

    public static IChatComponent component(String id) {
        return StatCollector.canTranslate(key(id)) ? new ChatComponentTranslation(key(id)) : new ChatComponentText(derivedName(id));
    }

    public static String derivedName(String id) {
        String path = id.substring(id.indexOf(':') + 1);
        String name = path.substring(path.lastIndexOf('/') + 1);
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
            if (word.isEmpty()) {
                continue;
            }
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
