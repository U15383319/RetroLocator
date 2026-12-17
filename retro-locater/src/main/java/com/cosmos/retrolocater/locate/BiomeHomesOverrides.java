package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.RetroLocater;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.annotation.Nullable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Loads optional user / modpack biome-to-dimension overrides from {@code config/retrolocater_biome_homes.json}.
 * Layered on top of {@link BiomeHomes}' built-in table so mod updates remain automatic while packs can add or override entries.
 */
final class BiomeHomesOverrides {

    static final String FILE_NAME = "retrolocater_biome_homes.json";

    private static final String DEFAULT_TEMPLATE = "{\n"
            + "  \"_comment\": [\n"
            + "    \"Optional biome-to-dimension overrides for Retro Locator Almanac (layered on top of the built-in table).\",\n"
            + "    \"Built-in entries stay in code so mod updates take effect automatically; add only extra mods or fixes here.\",\n"
            + "    \"Dimension names are lowercased with spaces as underscores (e.g. \\\"overworld\\\", \\\"nether\\\", \\\"the_end\\\", \\\"twilight_forest\\\").\",\n"
            + "    \"Set a biome or mod value to \\\"\\\" (empty string) to hide it from all dimensions.\",\n"
            + "    \"Re-entering a world reloads this file.\"\n"
            + "  ],\n"
            + "  \"modDimensions\": {},\n"
            + "  \"modHomes\": {},\n"
            + "  \"biomeDimensions\": {},\n"
            + "  \"selfNamedDimensions\": [],\n"
            + "  \"fullyKnownDimensions\": [],\n"
            + "  \"neverGenerated\": [],\n"
            + "  \"unlocatable\": []\n"
            + "}\n";

    static final BiomeHomesOverrides EMPTY = new BiomeHomesOverrides(
            Collections.emptyMap(),
            Collections.emptyMap(),
            Collections.emptyMap(),
            Collections.emptySet(),
            Collections.emptySet(),
            Collections.emptySet(),
            Collections.emptySet());

    final Map<String, String> modDimensions;
    final Map<String, String> modHomes;
    final Map<String, String> biomeDimensions;
    final Set<String> selfNamedDimensions;
    final Set<String> fullyKnownDimensions;
    final Set<String> neverGenerated;
    final Set<String> unlocatable;

    private BiomeHomesOverrides(Map<String, String> modDimensions,
                                Map<String, String> modHomes,
                                Map<String, String> biomeDimensions,
                                Set<String> selfNamedDimensions,
                                Set<String> fullyKnownDimensions,
                                Set<String> neverGenerated,
                                Set<String> unlocatable) {
        this.modDimensions = modDimensions;
        this.modHomes = modHomes;
        this.biomeDimensions = biomeDimensions;
        this.selfNamedDimensions = selfNamedDimensions;
        this.fullyKnownDimensions = fullyKnownDimensions;
        this.neverGenerated = neverGenerated;
        this.unlocatable = unlocatable;
    }

    static boolean isEmpty(BiomeHomesOverrides overrides) {
        return overrides.modDimensions.isEmpty()
                && overrides.modHomes.isEmpty()
                && overrides.biomeDimensions.isEmpty()
                && overrides.selfNamedDimensions.isEmpty()
                && overrides.fullyKnownDimensions.isEmpty()
                && overrides.neverGenerated.isEmpty()
                && overrides.unlocatable.isEmpty();
    }

    static void ensureTemplateExists(File file) {
        if (file.exists()) {
            return;
        }
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            writer.write(DEFAULT_TEMPLATE);
        } catch (IOException e) {
            RetroLocater.LOGGER.warn("Could not write default {}: {}", file.getName(), e.getMessage());
        }
    }

    static BiomeHomesOverrides loadFile(@Nullable File file) {
        if (file == null || !file.isFile()) {
            return EMPTY;
        }
        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            BiomeHomesOverrides loaded = parse(reader);
            if (!isEmpty(loaded)) {
                RetroLocater.LOGGER.info("Loaded biome dimension overrides from {} ({} biomes, {} mod dims, {} mod homes)",
                        file.getName(), loaded.biomeDimensions.size(), loaded.modDimensions.size(), loaded.modHomes.size());
            }
            return loaded;
        } catch (Exception e) {
            RetroLocater.LOGGER.warn("Failed to parse {}; falling back to built-in biome dimension table: {}",
                    file.getName(), e.getMessage());
            return EMPTY;
        }
    }

    static BiomeHomesOverrides parse(Reader reader) {
        JsonElement root = new JsonParser().parse(reader);
        if (root == null || !root.isJsonObject()) {
            return EMPTY;
        }
        JsonObject obj = root.getAsJsonObject();
        Map<String, String> modDimensions = readDimensionMap(obj.get("modDimensions"));
        Map<String, String> modHomes = readDimensionMap(obj.get("modHomes"));
        Map<String, String> biomeDimensions = readDimensionMap(obj.get("biomeDimensions"));
        Set<String> selfNamedDimensions = readLowerSet(obj.get("selfNamedDimensions"), false);
        Set<String> fullyKnownDimensions = readLowerSet(obj.get("fullyKnownDimensions"), true);
        for (String dim : modDimensions.values()) {
            if (!dim.isEmpty()) {
                fullyKnownDimensions.add(dim);
            }
        }
        Set<String> neverGenerated = readLowerSet(obj.get("neverGenerated"), false);
        Set<String> unlocatable = readLowerSet(obj.get("unlocatable"), false);
        return new BiomeHomesOverrides(
                Collections.unmodifiableMap(modDimensions),
                Collections.unmodifiableMap(modHomes),
                Collections.unmodifiableMap(biomeDimensions),
                Collections.unmodifiableSet(selfNamedDimensions),
                Collections.unmodifiableSet(fullyKnownDimensions),
                Collections.unmodifiableSet(neverGenerated),
                Collections.unmodifiableSet(unlocatable));
    }

    private static Map<String, String> readDimensionMap(@Nullable JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            return new HashMap<>();
        }
        Map<String, String> result = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            String key = entry.getKey();
            JsonElement value = entry.getValue();
            if (key == null || key.startsWith("_") || value == null || !value.isJsonPrimitive()) {
                continue;
            }
            String normKey = key.trim().toLowerCase(Locale.ROOT);
            if (!normKey.isEmpty()) {
                result.put(normKey, BiomeHomes.normalizeDimensionName(value.getAsString()));
            }
        }
        return result;
    }

    private static Set<String> readLowerSet(@Nullable JsonElement element, boolean asDimension) {
        if (element == null || !element.isJsonArray()) {
            return new HashSet<>();
        }
        Set<String> result = new HashSet<>();
        JsonArray array = element.getAsJsonArray();
        for (JsonElement item : array) {
            if (item == null || !item.isJsonPrimitive()) {
                continue;
            }
            String raw = item.getAsString();
            String norm = asDimension ? BiomeHomes.normalizeDimensionName(raw) : raw.trim().toLowerCase(Locale.ROOT);
            if (!norm.isEmpty()) {
                result.add(norm);
            }
        }
        return result;
    }

}
