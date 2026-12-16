package com.cosmos.retrolocater;

import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.util.GlobList;
import net.minecraftforge.common.config.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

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

    @Config.Comment("/locate biome")
    public static final Biomes biomes = new Biomes();

    @Config.Comment("Dedicated support for mods whose structures the generic detection can only name per mod")
    public static final Compat compat = new Compat();

    @Config.Comment({"/locate poi: nether portals, mob spawners, unopened loot chests and Future MC's bee nests and beehives, like later",
            "versions' points of interest. Only chunks that have loaded since Retro Locator Almanac was installed are known."})
    public static final Poi poi = new Poi();

    public static class General {

        @Config.Comment({"Structure ids that are never located or recorded. Ids in worldGenerators.disabledGenerators are hidden too.",
                "The default is Twilight Forest's placeholder for \"no structure here\".",
                "Matched case-insensitively, '*' is a wildcard. Example: \"somemod:*\""})
        public String[] disabledStructures = {"twilightforest:no_feature"};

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

        @Config.Comment({"Generators to ignore, by structure id (modid:ClassName) or fully qualified class name.", "'*' is a wildcard. Example: \"somemod:*\", \"com.example.gen.*\"",
                "The defaults are decorations that were mistaken for structures in testing: Quark stalactites and nether obsidian spikes, the boulders",
                "around Ice and Fire dragon roosts, Aether clouds, Atum's dead trees and springs, Betweenlands trees, mushrooms, logs and ores,",
                "AbyssalCraft's Abyssal lakes, Thaumcraft's trees, Erebus trees, mushrooms, logs, rocks, lakes, amber and gems, the Midnight's ores",
                "and its tree and mushroom templates, the Aurorian's willows (and its ruin templates, recorded by their generator already), BetterEnd's",
                "terrain features, Advent of Ascension's trees, plants, candy, crystals, corals, rocks and wreckage (and the further pieces of its",
                "structures built in parts), Lands of Icaria's pillars, NetherEx's biome features (its shrines and villages are recorded by their",
                "templates, its arches and mushrooms not), Deeper Depths' geodes and ores, Oceanic Expanse's icebergs, warm-ocean corals, rocks, tide pools, shell sand and coquina outcrops (and its shipwreck",
                "templates, recorded by their generator already), Future Decoration's deepslate, ores, geodes and plants (and its lush cave template, recorded by its generator), Cherry On's trees, petals and duplicate structure templates,",
                "Unseen's Nether Backport's ores, crimson/warped trees, basalt pillars, fossils, terrain patches, strider spawn markers and duplicate structure templates, Future MC's non-structure worldgen,",
                "Into The Maelstrom's ore veins, bare cliff ledges and the Crimson Kingdom (a whole",
                "dimension built from tiles) (and its generators, as its structures are recorded by their templates), Fish's Undead Rising's structure",
                "generator (its desert tombs are recorded by their template), Dynamic Trees, YUNG's Law's underground block replacement, TAIGA's ores,",
                "CoralReef's reefs and rocks, Biomes O' Plenty's terrain and tree decorators, Snow! Real Magic!'s snow layers, Charm's village",
                "decorations, Chisel's stone veins, Forestry's tree decorator, Ghost's Explosives' ores, BetterNether's biome event features, and the",
                "catch-all structure generators of Mystical World, Dungeon Tactics, Illagers+ and Bewitchment (whose structures are recorded by their",
                "own templates or per-structure generators)."})
        public String[] disabledGenerators = {"quark:SpeleothemGenerator", "quark:ObsidianSpikeGenerator", "iceandfire:WorldGenRoostBoulder", "aether_legacy:AetherGenClouds",
                "atum:WorldGenDeadwood", "atum:WorldGenSpring", "thebetweenlands:WorldGenWeedwoodTree", "thebetweenlands:WorldGenRottenWeedwoodTree",
                "thebetweenlands:WorldGenHearthgroveTree", "thebetweenlands:WorldGenNibbletwigTree", "thebetweenlands:WorldGenSapTree",
                "thebetweenlands:WorldGenRubberTree", "thebetweenlands:WorldGenBigBulbCappedMushroom", "thebetweenlands:WorldGenRottenLogs",
                "thebetweenlands:WorldGenBLMinable", "abyssalcraft:WorldGenAbyLake",
                "thaumcraft:WorldGenGreatwoodTrees", "thaumcraft:WorldGenSilverwoodTrees",
                "erebus:WorldGenAmberGround", "erebus:WorldGenBamboo", "erebus:WorldGenBigLogs", "erebus:WorldGenCypressTree",
                "erebus:WorldGenErebusHugeTree", "erebus:WorldGenEucalyptusTree", "erebus:WorldGenGiantMushrooms", "erebus:WorldGenMarshwoodTree",
                "erebus:WorldGenRedGem", "erebus:WorldGenRottenTreeStump", "erebus:WorldGenBaobabTree", "erebus:WorldGenPetrifiedTrees",
                "erebus:WorldGenRockSpike", "erebus:WorldGenDesertRockGneiss", "erebus:WorldGenErebusLakesWithEdge",
                "midnight:MidnightOreGenerator", "midnight:mushroom/*", "midnight:trees/*",
                "theaurorian:weepingwillow/*", "theaurorian:ruins/*",
                "betterendforge:ArchFeature", "betterendforge:ThinArchFeature", "betterendforge:EndLakeFeature", "betterendforge:IceStarFeature",
                "betterendforge:JellyshroomFeature", "betterendforge:LucerniaFeature", "betterendforge:MossyGlowshroomFeature",
                "betterendforge:TunelCaveFeature",
                "aoa3:*Tree*", "aoa3:*CandyCane*", "aoa3:Lollypop*", "aoa3:SwirlPop*", "aoa3:*Chocolate*", "aoa3:CandyStack", "aoa3:CandyTube",
                "aoa3:*PeppermintStack", "aoa3:*CrystalChunk*", "aoa3:*Coral*", "aoa3:*BaronRock*", "aoa3:BaronArch*", "aoa3:AbyssalArch*",
                "aoa3:Blood*", "aoa3:BulbStock", "aoa3:Eye*", "aoa3:ShadeBush*", "aoa3:Celebulb", "aoa3:CelevePole", "aoa3:*Deepshroom*",
                "aoa3:DeepSpire*", "aoa3:FossilisedRibs*", "aoa3:BoneCircle", "aoa3:DawnCage*", "aoa3:*Starflower*", "aoa3:*Tulip",
                "aoa3:DayseeFlower", "aoa3:GardenGrass", "aoa3:MarshLilly*", "aoa3:Sunflower*", "aoa3:WizardFlower", "aoa3:*Havendales",
                "aoa3:RockriderBoulder", "aoa3:*LelyetianStem", "aoa3:*LelyetianWiggler", "aoa3:GrawPillar", "aoa3:LunarIsland*",
                "aoa3:Fungshroom", "aoa3:Tiny*", "aoa3:MiniTentacles", "aoa3:Toxic*", "aoa3:VoxBranch*", "aoa3:VoxFungi",
                "aoa3:*DegradedLampPost", "aoa3:DegradedSupportBeam*", "aoa3:ShyreDecoration*", "aoa3:*ShyreStock",
                // Further pieces of structures built in parts: the first piece stands for the whole
                "aoa3:*Pt2", "aoa3:*Pt3", "aoa3:*Pt4", "aoa3:*Pt5", "aoa3:*Pt6", "aoa3:*Pt7", "aoa3:*Pt8",
                "landsoficaria:pillar/*",
                "netherex:BiomeTraitGenerationHandler", "netherex:soul_sandstone_arch/*", "netherex:spoul_shroom/*",
                "deeperdepths:WorldGenGeodes", "deeperdepths:geode/*", "deeperdepths:DDOreGen", "deeperdepths:WorldGenOre",
                "deeperdepths:WorldGenSimpleOre", "deeperdepths:trial_chambers/*",
                "oe:GeneratorFrozenOcean", "oe:GeneratorWarmOcean", "oe:GeneratorCoquinaOutcrop", "oe:coquina_outcrop*",
                "oe:shipwreck_*", "oe:WorldGenBlueIce", "oe:WorldGenShoreRock", "oe:WorldGenTidePools", "oe:WorldGenShellSand",
                "oe:WorldGenOceanPatch", "oe:WorldGenPrismarinePot", "oe:WorldGenCoral*", "oe:CoralGen",
                "fd:ModDeepslateGen", "fd:ModAmethystGen", "fd:ModWorldGenNew", "fd:ModWorldGenOld", "fd:ModPlantGen",
                "fd:WorldGenAzaleaTree", "fd:WorldGenBigAzaleaTree", "fd:*_geode", "fd:lush_cave",
                "suikecherry:CherryTreeGen", "suikecherry:PetalsGen", "suikecherry:underwater_ruin/*", "suikecherry:trail_ruins/*",
                "suikecherry:desert_well", "suikecherry:treasure_room/*",
                "nb:NBOreGen", "nb:WorldGenNetherOre", "nb:WorldGenNetherStructures",
                "nb:WorldGenCrimsonTree", "nb:WorldGenWarpedTree", "nb:trees/*",
                "nb:WorldGenBasaltTop", "nb:WorldGenBasaltHeights", "nb:WorldGenRandBlackStone", "nb:basalt/*",
                "nb:WorldGenSoulSandPatches", "nb:WorldGenSoulFire", "nb:WorldGenCrimsonPlant", "nb:WorldGenCrimsonVines",
                "nb:WorldGenWarpedPlant", "nb:WorldGenWarpedVines", "nb:WorldGenFossils", "nb:fossils/*",
                "nb:WorldGenReplaceOnRand", "nb:WorldGenStriderSpawn", "nb:misc/*", "nb:bastion/*", "nb:portals/*",
                "futuremc:*",
                "mm:crimson_kingdom/*", "mm:WorldGenCrimsonKingdomChunk", "mm:WorldGenLongVein", "mm:WorldGenOre", "mm:WorldGenCliffLedge",
                "mm:WorldGenSmallLedge", "mm:WorldGenCliffStructureLedge", "mm:WorldGenMaelstromCave", "mm:WorldGenStructure",
                "mm:WorldGenCustomStructures*", "mod_lavacow:StructureGenerator",
                "dynamictrees:WorldGeneratorTrees", "yungslaw:BlockGenerator", "taiga:WorldGen",
                "coralreef:GeneratorReef", "coralreef:WorldGenRock", "biomesoplenty:*",
                "snowrealmagic:SnowGenerator", "charm:VillageDecorations", "chisel:GenerationHandler",
                "forestry:TreeDecorator", "ghostsexplosives:WorldGeneratorOres", "betternether:EventsHandler",
                "mysticalworld:StructureGenerator", "dungeontactics:DTWorldGen",
                "illagers_plus:WorldGenCustomStructures", "bewitchment:ModWorldGen"};

        @Config.Comment({"Generators whose every non-air block counts, including terrain-like blocks (dirt, grass, leaves...) that are normally ignored.",
                "For structures made of natural blocks, e.g. \"tconstruct:SlimeIslandGenerator\". Same id/class/wildcard format as disabledGenerators."})
        public String[] forcedGenerators = {"tconstruct:SlimeIslandGenerator", "tconstruct:MagmaSlimeIslandGenerator", "quark:UndergroundBiomes"};

        @Config.Comment("Log every generation step that placed blocks, with its block count, size and density, and whether it was recorded. Use it to tune the thresholds above.")
        public boolean logCandidates = false;

    }

    public static class Biomes {

        @Config.Comment("How far /locate biome searches, in blocks. Rare biomes need a larger radius, larger radii take longer when the biome is missing.")
        @Config.RangeInt(min = 64, max = 100000)
        public int searchRadius = 6400;

        @Config.Comment({"How far /retrolocate biome list samples around you, in blocks. It lists the biomes found in that area,",
                "since there is no general way to ask a dimension which biomes it generates."})
        @Config.RangeInt(min = 64, max = 16000)
        public int listRadius = 2048;

    }

    public static class Poi {

        @Config.Comment("Keep track of nether portals, mob spawners, unopened loot chests, bee nests and beehives for /locate poi")
        public boolean enabled = true;

        @Config.Comment("How far /locate poi searches, in blocks (later versions use 256)")
        @Config.RangeInt(min = 16, max = 30000)
        public int searchRadius = 256;

    }

    public static class Compat {

        @Config.Comment({"Locate Recurrent Complex structures by their own names (reccomplex:<structure>), read from Recurrent Complex's",
                "record of generated structures. That record also covers structures generated before Retro Locator Almanac was installed."})
        @Config.RequiresMcRestart
        public boolean recurrentComplex = true;

        @Config.Comment("Also list Recurrent Complex decorations: trees, mushrooms and other structures that only generate as biome decoration or from saplings")
        public boolean recurrentComplexDecorations = false;

        @Config.Comment({"Locate Lycanites Mobs dungeons by kind (lycanitesmobs:<dungeon>), read from the dungeons Lycanites plans ahead and saves",
                "with the world: exact, also where nothing has generated yet."})
        @Config.RequiresMcRestart
        public boolean lycanitesMobs = true;

        @Config.Comment({"Read the structures Electroblob's Wizardry saves with the world, so the ones generated before Retro Locator Almanac was installed",
                "are found too (its structures are also predicted, see predictStructures)."})
        @Config.RequiresMcRestart
        public boolean wizardry = true;

        @Config.Comment({"Locate Battle Towers (battletowers:battle_tower) from the list of towers the mod keeps, including towers generated before",
                "Retro Locator Almanac was installed. Where towers go depends on the order chunks generate in, so new ones can't be predicted."})
        @Config.RequiresMcRestart
        public boolean battleTowers = true;

        @Config.Comment({"Locate Raids Backport's pillager outposts (raids:WorldGenOutpost) from the list the mod keeps as well, including outposts",
                "generated before Retro Locator Almanac was installed."})
        @Config.RequiresMcRestart
        public boolean raidsOutposts = true;

        @Config.Comment({"Locate Ice and Fire: RotN Edition's structures (2.1.0 and later) from the list the mod keeps, including ones generated before",
                "Retro Locator Almanac was installed. Its generator differs from the versions that are predicted, so they aren't predicted."})
        @Config.RequiresMcRestart
        public boolean iceAndFireRotN = true;

        @Config.Comment({"Locate Astral Sorcery shrines and ruins by kind, from the list Astral Sorcery keeps, including ones generated before",
                "Retro Locator Almanac was installed. Where they go depends on the order chunks generate in, so new ones can't be predicted."})
        @Config.RequiresMcRestart
        public boolean astralSorcery = true;

        @Config.Comment({"Locate Chocolate Quest Repoured dungeons by kind (cqrepoured:<dungeon>): the ones generated from CQR's own record (also",
                "from before Retro Locator Almanac was installed), the others by asking CQR where it will put them, which only depends on the seed."})
        @Config.RequiresMcRestart
        public boolean chocolateQuest = true;

        @Config.Comment({"Locate pieces other mods add to vanilla villages (e.g. waystones:village_waystone). A village's layout follows from the seed,",
                "so they are found exactly, also in villages that haven't generated yet."})
        @Config.RequiresMcRestart
        public boolean villagePieces = true;

        @Config.Comment({"Predict where structures of supported mods generate, from the seed and biomes, so they can be found in unexplored areas too.",
                "Replays the mods' own placement rules: Tinkers' Construct islands, Ice and Fire structures (1.9.1), Quark pirate ships, archaeologist",
                "houses, nether fossils and underground biomes (r1.6), Mowzie's Mobs Wroughtnaut chambers and Barakoa villages, Roguelike Dungeons,",
                "Electroblob's Wizardry towers, obelisks, shrines and library ruins (4.3), Doomlike Dungeons.",
                "Some predictions are wrong (the terrain or the mod's spacing rules rule them out); they are marked and skipped once the area generates."})
        @Config.RequiresMcRestart
        public boolean predictStructures = true;

        @Config.Comment({"Predicted structures to leave out entirely, by id; '*' is a wildcard, e.g. \"iceandfire:*\". Every search then only finds",
                "them where they already generated, whatever its mode: for predictions that are wrong in this modpack (another mod changes the",
                "terrain they need), or structures players should find by exploring."})
        @Config.RequiresMcRestart
        public String[] disabledPredictions = {};

        @Config.Comment({"How searches (/locate, compasses) treat structures found from the seed, by how reliable they are (see the reliability",
                "tiers in the docs): PREDICT hands the position out as it is, CONFIRM first generates the chunks it is decided in to see whether",
                "the structure is really there (trying the next one if not; generated chunks stay in the world for good), GENERATED only finds",
                "the ones that already generated. Exact positions are never confirmed, there is nothing to settle. By default no search",
                "generates anything: the less reliable predictions are only used where players choose to (playerChoice)."})
        public SearchByReliability searchByReliability = new SearchByReliability();

        @Config.Comment({"Whether players choose for each search how it treats predictions (a compass button, an argument of /locate):",
                "as the server is set up (searchByReliability), predict, confirm all, or only what already generated. Searches stay as the",
                "server is set up until a player chooses otherwise. Turn it off on servers where players shouldn't make searches generate chunks,",
                "or set choiceOperatorsOnly."})
        public boolean playerChoice = true;

        @Config.Comment("With playerChoice, only operators (permission level 2, like /locate) choose; other players search as the server is set up")
        public boolean choiceOperatorsOnly = false;

        @Config.Comment({"How long one search keeps confirming, in seconds, before giving up and handing out the next prediction unconfirmed.",
                "This is how long the player waits at most (a prediction already being generated is finished first)."})
        @Config.RangeInt(min = 1, max = 300)
        public int confirmMaxSeconds = 20;

        @Config.Comment({"How many predictions one search generates at most before giving up, whatever the time. Each takes 4 chunks (9 for Tinkers'",
                "islands)."})
        @Config.RangeInt(min = 1, max = 256)
        public int confirmMaxCandidates = 64;

        @Config.Comment({"How long confirming may generate chunks each tick, in milliseconds, for all searches together; at least one chunk is",
                "generated per tick. A tick has 50 ms, a busy server has less to spare."})
        @Config.RangeInt(min = 1, max = 50)
        public int confirmMillisPerTick = 20;

        @Config.Comment("How far predicted structures are searched for, in blocks")
        @Config.RangeInt(min = 256, max = 32000)
        public int predictionSearchRadius = 4096;

    }

    /**
     * What searches do with each reliability tier as the server is set up: PREDICT, CONFIRM or GENERATED
     */
    public static class SearchByReliability {

        @Config.Comment("Structures whose position follows from the seed alone: vanilla's, planned or on a fixed grid (PREDICT or GENERATED)")
        public SearchMode exact = SearchMode.PREDICT;

        @Config.Comment("Predictions that four in five or more times had the structure in testing")
        public SearchMode high = SearchMode.PREDICT;

        @Config.Comment("Two in five to four in five")
        public SearchMode medium = SearchMode.PREDICT;

        @Config.Comment("One in five to two in five")
        public SearchMode low = SearchMode.GENERATED;

        @Config.Comment("Fewer than one in five: the structure needs terrain that is rarely there")
        @Config.Name("very_low")
        public SearchMode veryLow = SearchMode.GENERATED;

        @Config.Comment("Not tested enough, or a version of the mod that decides differently from the tested one")
        public SearchMode unknown = SearchMode.GENERATED;

        public SearchMode of(Reliability tier) {
            switch (tier) {
                case EXACT:
                    return exact;
                case HIGH:
                    return high;
                case MEDIUM:
                    return medium;
                case LOW:
                    return low;
                case VERY_LOW:
                    return veryLow;
                default:
                    return unknown;
            }
        }

    }

    /**
     * Ids switched off by active compat modules, e.g. the per-mod catch-all ids a compat module replaces
     */
    private static final List<String> COMPAT_DISABLED = new CopyOnWriteArrayList<>();

    private static volatile GlobList disabledStructuresCache;
    private static volatile GlobList disabledGeneratorsCache;
    private static volatile GlobList forcedGeneratorsCache;

    public static boolean isStructureDisabled(String id) {
        GlobList list = disabledStructuresCache;
        if (list == null) {
            // A disabled generator's id also hides what it recorded before it was disabled
            List<String> globs = new ArrayList<>(Arrays.asList(general.disabledStructures));
            globs.addAll(Arrays.asList(worldGenerators.disabledGenerators));
            disabledStructuresCache = list = new GlobList(withCompatDisabled(globs.toArray(new String[0])));
        }
        return list.matches(id);
    }

    public static boolean isGeneratorDisabled(String id, String className) {
        GlobList list = disabledGeneratorsCache;
        if (list == null) {
            disabledGeneratorsCache = list = new GlobList(withCompatDisabled(worldGenerators.disabledGenerators));
        }
        return list.matches(id) || list.matches(className);
    }

    public static boolean isPredictionDisabled(String id) {
        return new GlobList(compat.disabledPredictions).matches(id);
    }

    public static boolean isGeneratorForced(String id, String className) {
        GlobList list = forcedGeneratorsCache;
        if (list == null) {
            forcedGeneratorsCache = list = new GlobList(worldGenerators.forcedGenerators);
        }
        return list.matches(id) || list.matches(className);
    }

    /**
     * Stops recording and locating an id (wildcards allowed) because a compat module covers it better
     */
    public static void disableForCompat(String glob) {
        COMPAT_DISABLED.add(glob);
        invalidateCaches();
    }

    private static String[] withCompatDisabled(String[] configured) {
        List<String> all = new ArrayList<>(Arrays.asList(configured));
        all.addAll(COMPAT_DISABLED);
        return all.toArray(new String[0]);
    }

    static void invalidateCaches() {
        disabledStructuresCache = null;
        disabledGeneratorsCache = null;
        forcedGeneratorsCache = null;
    }

}
