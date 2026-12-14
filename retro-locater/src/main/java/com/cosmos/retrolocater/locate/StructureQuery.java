package com.cosmos.retrolocater.locate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * What the player typed after /locate, matched case-insensitively against an id ("modid:path/name").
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

    public static String normalize(String id) {
        return id.trim().replace(' ', '_').toLowerCase(Locale.ROOT);
    }

    public static String toId(String namespace, String name) {
        return namespace + ":" + name.trim().replace(' ', '_');
    }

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
        List<String> forms = forms(id);
        for (String form : hasNamespace(text) ? forms.subList(0, 1) : forms.subList(1, forms.size())) {
            if (glob != null ? glob.matcher(form).matches() : form.equals(text)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasNamespace(String text) {
        return text.indexOf(':') >= 0;
    }

}
