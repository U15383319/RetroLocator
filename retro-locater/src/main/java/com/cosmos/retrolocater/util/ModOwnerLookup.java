package com.cosmos.retrolocater.util;

import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

import javax.annotation.Nullable;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLDecoder;
import java.security.CodeSource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Figures out which mod a class belongs to, so structures can be namespaced with a mod id.
 */
public final class ModOwnerLookup {

    public static final String UNKNOWN = "unknown";

    private static final Map<Class<?>, String> CACHE = new ConcurrentHashMap<>();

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
        if (className.startsWith("net.minecraftforge.")) {
            return "forge";
        }
        File source = sourceOf(clazz);
        String best = null;
        int bestScore = -1;
        for (ModContainer mod : Loader.instance().getActiveModList()) {
            int packageScore = packageMatch(mod, className);
            int score;
            if (source != null && isFromSource(source, mod.getSource())) {
                // Several mods can share one jar, prefer the one whose package matches best
                score = 10000 + packageScore;
            } else if (packageScore > 0) {
                score = packageScore;
            } else {
                continue;
            }
            if (score > bestScore) {
                bestScore = score;
                best = mod.getModId();
            }
        }
        return best == null ? UNKNOWN : best;
    }

    private static int packageMatch(ModContainer mod, String className) {
        Object instance = mod.getMod();
        if (instance == null) {
            return 0;
        }
        String modClass = instance.getClass().getName();
        int lastDot = modClass.lastIndexOf('.');
        if (lastDot <= 0) {
            return 0;
        }
        String modPackage = modClass.substring(0, lastDot + 1);
        return className.startsWith(modPackage) ? modPackage.length() : 0;
    }

    private static boolean isFromSource(File classSource, @Nullable File modSource) {
        if (modSource == null) {
            return false;
        }
        // A dedicated server knows its mods as "./mods/x.jar": compare the files, not how their paths are written
        modSource = canonical(modSource);
        if (classSource.equals(modSource)) {
            return true;
        }
        // Dev environment: classes live in an output directory
        return modSource.isDirectory() && classSource.getPath().startsWith(modSource.getPath() + File.separator);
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
            // LaunchClassLoader reports "jar:file:/path/mod.jar!/pkg/Cls.class"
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
        try {
            return file.getCanonicalFile();
        } catch (IOException e) {
            return file.getAbsoluteFile();
        }
    }

}
