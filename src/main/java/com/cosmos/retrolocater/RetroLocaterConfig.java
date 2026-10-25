package com.cosmos.retrolocater;

import com.cosmos.retrolocater.util.GlobList;
import net.minecraftforge.common.config.Config;

@Config(modid = Tags.MOD_ID)
public class RetroLocaterConfig {

    @Config.Comment("General settings")
    public static final General general = new General();

    @Config.Comment("Structures generated through MapGenStructure (the vanilla village/stronghold system). Positions are predicted, so unexplored structures can be found too.")
    public static final MapGen mapGenStructures = new MapGen();

    @Config.Comment("Structures placed from structure templates (.nbt files loaded through TemplateManager). Recorded as they generate.")
    public static final Templates templates = new Templates();

    @Config.Comment({"Structures placed by world generation code: IWorldGenerators, Forge terrain event listeners (PopulateChunkEvent, DecorateBiomeEvent...)",
            "and mod WorldGenerators. Recorded as they generate, detected with a block-count heuristic and named after the class that placed them."})
    public static final WorldGenerators worldGenerators = new WorldGenerators();

    public static class General {

        @Config.Comment({"Structure ids that are never located or recorded.", "Matched case-insensitively, '*' is a wildcard. Example: \"somemod:*\""})
        public String[] disabledStructures = new String[0];

    }

    public static class MapGen {

        @Config.Comment("Discover MapGenStructure instances as they generate and use them for /locate")
        public boolean enabled = true;

    }

    public static class Templates {

        @Config.Comment("Record structure template placements")
        public boolean enabled = true;

        @Config.Comment("Only record placements happening while a chunk is being populated (ignores structure blocks, items that spawn buildings, etc.)")
        public boolean onlyDuringWorldGen = true;

        @Config.Comment("Also record templates in the minecraft namespace (igloos, mansion and end city pieces, fossils). Vanilla /locate already covers most of these.")
        public boolean includeVanilla = false;

    }

    public static class WorldGenerators {

        @Config.Comment("Record structures placed by IWorldGenerators")
        public boolean enabled = true;

        @Config.Comment("Minimum number of structural blocks (not air, liquids, plants, leaves, ores or natural terrain) one generator must place in one call to count as a structure")
        @Config.RangeInt(min = 1)
        public int minBlocks = 48;

        @Config.Comment("Minimum ratio of structural blocks to the volume of their bounding box. Filters out generators that scatter blocks over a whole chunk.")
        @Config.RangeDouble(min = 0, max = 1)
        public double minDensity = 0.08;

        @Config.Comment("Steps placing at least this many structural blocks count as a structure whatever their density (large sprawling dungeons)")
        @Config.RangeInt(min = 1)
        public int largeStructureBlocks = 2000;

        @Config.Comment({"Generators to ignore, by structure id (modid:ClassName) or fully qualified class name.", "'*' is a wildcard. Example: \"somemod:*\", \"com.example.gen.*\""})
        public String[] disabledGenerators = new String[0];

        @Config.Comment({"Generators whose every non-air block counts, including terrain-like blocks (dirt, grass, leaves...) that are normally ignored.",
                "For structures made of natural blocks, e.g. \"tconstruct:SlimeIslandGenerator\". Same id/class/wildcard format as disabledGenerators."})
        public String[] forcedGenerators = {"tconstruct:SlimeIslandGenerator"};

        @Config.Comment("Log every generation step that placed blocks, with its block count, size and density, and whether it was recorded. Use it to tune the thresholds above.")
        public boolean logCandidates = false;

    }

    private static volatile GlobList disabledStructuresCache;
    private static volatile GlobList disabledGeneratorsCache;
    private static volatile GlobList forcedGeneratorsCache;

    public static boolean isStructureDisabled(String id) {
        GlobList list = disabledStructuresCache;
        if (list == null) {
            disabledStructuresCache = list = new GlobList(general.disabledStructures);
        }
        return list.matches(id);
    }

    public static boolean isGeneratorDisabled(String id, String className) {
        GlobList list = disabledGeneratorsCache;
        if (list == null) {
            disabledGeneratorsCache = list = new GlobList(worldGenerators.disabledGenerators);
        }
        return list.matches(id) || list.matches(className);
    }

    public static boolean isGeneratorForced(String id, String className) {
        GlobList list = forcedGeneratorsCache;
        if (list == null) {
            forcedGeneratorsCache = list = new GlobList(worldGenerators.forcedGenerators);
        }
        return list.matches(id) || list.matches(className);
    }

    static void invalidateCaches() {
        disabledStructuresCache = null;
        disabledGeneratorsCache = null;
        forcedGeneratorsCache = null;
    }

}
