package com.cosmos.retrolocater.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Case-insensitive patterns where '*' matches anything. Results are remembered: lists are rebuilt when the config
 * changes, and they are asked about the same few ids over and over during world generation.
 */
public final class GlobList {

    private final List<Pattern> patterns = new ArrayList<>();
    private final Map<String, Boolean> results = new ConcurrentHashMap<>();

    public GlobList(String[] globs) {
        for (String glob : globs) {
            if (glob == null || glob.trim().isEmpty()) {
                continue;
            }
            StringBuilder regex = new StringBuilder();
            for (String part : glob.trim().split("\\*", -1)) {
                if (regex.length() > 0) {
                    regex.append(".*");
                }
                regex.append(Pattern.quote(part));
            }
            patterns.add(Pattern.compile(regex.toString(), Pattern.CASE_INSENSITIVE));
        }
    }

    public boolean matches(String value) {
        if (patterns.isEmpty()) {
            return false;
        }
        return results.computeIfAbsent(value, this::compute);
    }

    private boolean compute(String value) {
        for (Pattern pattern : patterns) {
            if (pattern.matcher(value).matches()) {
                return true;
            }
        }
        return false;
    }

}
