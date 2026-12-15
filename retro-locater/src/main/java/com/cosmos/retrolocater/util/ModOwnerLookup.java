package com.cosmos.retrolocater.util;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;

import javax.annotation.Nullable;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLDecoder;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Figures out which mod a class belongs to, so structures and biomes can be namespaced with a mod id.
 * Caches each active mod's canonical source path once so lookups never repeat filesystem syscalls on large modpacks.
 */
public final class ModOwnerLookup {

    public static final String UNKNOWN = "unknown";

    private static final Map<Class<?>, String> CACHE = new ConcurrentHashMap<>();
    private static final Map<File, File> CANONICAL_CACHE = new ConcurrentHashMap<>();
    private static volatile ModIndex modIndex;

    private ModOwnerLookup() {
    }

    public static String ownerOf(Class<?> clazz) {
        return CACHE.computeIfAbsent(clazz, ModOwnerLookup::compute);
    }

    private static String compute(Class<?> clazz) {
        String className = clazz.getName();
        if (className.startsWith("net.minecraft.")) {
            return "minecraft";
        }
        if (className.startsWith("net.minecraftforge.") || className.startsWith("cpw.mods.fml.")) {
            return "forge";
        }
        ModIndex index = getModIndex();
        File source = sourceOf(clazz);
        String best = null;
        int bestScore = -1;
        if (source != null) {
            List<ModEntry> exact = index.byCanonicalSource.get(source);
            if (exact != null) {
                for (ModEntry mod : exact) {
                    int score = 10000 + mod.packageMatch(className);
                    if (score > bestScore) {
                        bestScore = score;
                        best = mod.modId;
                    }
                }
            }
            if (best == null && !index.dirMods.isEmpty()) {
                String classPath = source.getPath();
                for (ModEntry mod : index.dirMods) {
                    if (classPath.startsWith(mod.dirPrefix)) {
                        int score = 10000 + mod.packageMatch(className);
                        if (score > bestScore) {
                            bestScore = score;
                            best = mod.modId;
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        for (ModEntry mod : index.allMods) {
            int score = mod.packageMatch(className);
            if (score > bestScore && score > 0) {
                bestScore = score;
                best = mod.modId;
            }
        }
        return best == null ? UNKNOWN : best;
    }

    private static ModIndex getModIndex() {
        List<ModContainer> active = Loader.instance().getActiveModList();
        ModIndex current = modIndex;
        if (current != null && current.modCount == active.size()) {
            return current;
        }
        ModIndex built = buildIndex(active);
        modIndex = built;
        return built;
    }

    private static ModIndex buildIndex(List<ModContainer> active) {
        Map<File, List<ModEntry>> bySource = new HashMap<>();
        List<ModEntry> dirMods = new ArrayList<>();
        List<ModEntry> allMods = new ArrayList<>(active.size());
        Map<File, File> canonicalCache = new HashMap<>();
        for (ModContainer mod : active) {
            String modPackage = extractPackage(mod);
            File rawSource = mod.getSource();
            File canon = null;
            String dirPrefix = null;
            if (rawSource != null) {
                canon = canonicalCache.computeIfAbsent(rawSource, ModOwnerLookup::canonical);
                if (canon.isDirectory()) {
                    dirPrefix = canon.getPath() + File.separator;
                }
            }
            ModEntry entry = new ModEntry(mod.getModId(), modPackage, dirPrefix);
            allMods.add(entry);
            if (canon != null) {
                bySource.computeIfAbsent(canon, k -> new ArrayList<>(2)).add(entry);
                if (dirPrefix != null) {
                    dirMods.add(entry);
                }
            }
        }
        return new ModIndex(active.size(), bySource, dirMods, allMods);
    }

    @Nullable
    private static String extractPackage(ModContainer mod) {
        Object instance = mod.getMod();
        if (instance == null) {
            return null;
        }
        String modClass = instance.getClass().getName();
        int lastDot = modClass.lastIndexOf('.');
        return lastDot <= 0 ? null : modClass.substring(0, lastDot + 1);
    }

    private static final class ModIndex {
        final int modCount;
        final Map<File, List<ModEntry>> byCanonicalSource;
        final List<ModEntry> dirMods;
        final List<ModEntry> allMods;

        ModIndex(int modCount, Map<File, List<ModEntry>> byCanonicalSource, List<ModEntry> dirMods, List<ModEntry> allMods) {
            this.modCount = modCount;
            this.byCanonicalSource = byCanonicalSource;
            this.dirMods = dirMods;
            this.allMods = allMods;
        }
    }

    private static final class ModEntry {
        final String modId;
        @Nullable
        final String modPackage;
        @Nullable
        final String dirPrefix;

        ModEntry(String modId, @Nullable String modPackage, @Nullable String dirPrefix) {
            this.modId = modId;
            this.modPackage = modPackage;
            this.dirPrefix = dirPrefix;
        }

        int packageMatch(String className) {
            return modPackage != null && className.startsWith(modPackage) ? modPackage.length() : 0;
        }
    }

    @Nullable
    private static File sourceOf(Class<?> clazz) {
        try {
            CodeSource codeSource = clazz.getProtectionDomain().getCodeSource();
            if (codeSource == null || codeSource.getLocation() == null) {
                return null;
            }
            URL url = codeSource.getLocation();
            String path = url.toString();
            if (path.startsWith("jar:")) {
                int separator = path.indexOf("!/");
                path = path.substring(4, separator < 0 ? path.length() : separator);
            }
            if (!path.startsWith("file:")) {
                return null;
            }
            return canonical(new File(URLDecoder.decode(new URL(path).getPath(), "UTF-8")));
        } catch (Exception e) {
            return null;
        }
    }

    private static File canonical(File file) {
        return CANONICAL_CACHE.computeIfAbsent(file, f -> {
            try {
                return f.getCanonicalFile();
            } catch (IOException e) {
                return f.getAbsoluteFile();
            }
        });
    }

}
