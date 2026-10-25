package com.cosmos.retrolocater.api;

import com.cosmos.retrolocater.record.StructureRecorder;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Entry points for mods (or compat code) that want their structures to work with /locate
 * beyond what Retro Locater detects on its own.
 */
public final class RetroLocaterAPI {

    private static final Map<String, IStructureLocator> LOCATORS = new LinkedHashMap<>();
    private static final List<IStructureSource> SOURCES = new ArrayList<>();

    private RetroLocaterAPI() {
    }

    /**
     * Registers a locator that can predict where a structure is, e.g. from the world seed.
     *
     * @param id structure id shown in /locate, preferably "modid:name"
     */
    public static synchronized void registerLocator(String id, IStructureLocator locator) {
        LOCATORS.put(id, locator);
    }

    /**
     * Registers a source of structures whose ids are only known at runtime.
     */
    public static synchronized void registerSource(IStructureSource source) {
        SOURCES.add(source);
    }

    /**
     * Remembers that a structure was generated, so /locate can find it later. Persisted with the world.
     * Pieces of the same structure placed close together are merged.
     *
     * @param id structure id shown in /locate, preferably "modid:name"
     */
    public static void recordStructure(World world, String id, StructureBoundingBox box) {
        StructureRecorder.record(world, id, box);
    }

    public static synchronized Map<String, IStructureLocator> getLocators() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(LOCATORS));
    }

    public static synchronized List<IStructureSource> getSources() {
        return Collections.unmodifiableList(new ArrayList<>(SOURCES));
    }

}
