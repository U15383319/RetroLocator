package com.cosmos.retrolocater.locate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * What the player typed after /locate, matched case-insensitively against a structure id ("modid:path/name")
 * as a whole or against any tail of its path ("path/name", "name"). '*' is a wildcard, so
 * "somemod:tower*", "druid_hut*" and "*dungeon*" all work.
 */
public final class StructureQuery {

    private final String text;
    private final Pattern glob;

    private StructureQuery(String text, Pattern glob) {
        this.text = text;
        this.glob = glob;
    }

    public static StructureQuery parse(String input) {
        String normalized = normalize(input);
        if (!normalized.contains("*")) {
            return new StructureQuery(normalized, null);
        }
        StringBuilder regex = new StringBuilder();
        for (String part : normalized.split("\\*", -1)) {
            if (regex.length() > 0) {
                regex.append(".*");
            }
            regex.append(Pattern.quote(part));
        }
        return new StructureQuery(normalized, Pattern.compile(regex.toString()));
    }

    /**
     * Ids are single command arguments, so spaces become underscores.
     */
    public static String normalize(String id) {
        return id.trim().replace(' ', '_').toLowerCase(Locale.ROOT);
    }

    public static String toId(String namespace, String name) {
        return namespace + ":" + name.trim().replace(' ', '_');
    }

    /**
     * The id and every tail of its path, normalized: "a:x/y/z" gives "a:x/y/z", "x/y/z", "y/z" and "z".
     */
    public static List<String> forms(String id) {
        String full = normalize(id);
        List<String> forms = new ArrayList<>();
        forms.add(full);
        String path = full.substring(full.indexOf(':') + 1);
        while (true) {
            forms.add(path);
            int slash = path.indexOf('/');
            if (slash < 0) {
                return forms;
            }
            path = path.substring(slash + 1);
        }
    }

    public boolean matches(String id) {
        for (String form : forms(id)) {
            if (glob != null ? glob.matcher(form).matches() : form.equals(text)) {
                return true;
            }
        }
        return false;
    }

}
