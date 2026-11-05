package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Advent of Ascension's structures (3.3.6). Each dimension's chunk generator decides its structures as the chunk
 * populates: it seeds its random from the world seed and the chunk the way vanilla does, digs lakes or places
 * floating islands in a few dimensions (rolls that don't depend on the terrain), then rolls 1 in each structure's
 * configured chance, in a fixed order. A structure that hits takes a random spot in the chunk and is built if the
 * terrain there suits it (the right surface block, air above...); either way the rest of its group isn't rolled.
 * Groups after a hit can't be told: building the structure draws from the same random. The overworld's and the
 * nether's structures come from AoA's IWorldGenerator the same way, after its ore veins.
 */
public final class AoAStructurePrediction {

    private static final String MOD_ID = "aoa3";
    private static final String TESTED_VERSION = "3.3.6";
    private static final String PACKAGE = "net.tslat.aoa3.";
    private static final String STRUCTURE_CONFIG = PACKAGE + "utils.ConfigurationUtil$StructureConfig";
    private static final String ORE_CONFIG = PACKAGE + "utils.ConfigurationUtil$OreConfig";
    private static final Predicate<Biome> OCEANS = biome -> biome == Biomes.OCEAN || biome == Biomes.DEEP_OCEAN;
    private static final Pattern TOKEN = Pattern.compile("[()|]|[^\\s()|]+");
    private static final Pattern PLACE = Pattern.compile("([A-Z]\\w*)(?:@(\\d+),(\\d+))?");

    /**
     * Where each structure's blocks are centred, relative to the position it is generated at: the middle of the
     * offsets its build() places blocks at, which is where its recorded instance is centred
     */
    private static final Map<String, int[]> CENTRES = centres(
            "IllusionTree 9 9, JaweHut 5 5, FleshTemple 6 6, AbyssalLottoHut 3 3, ShadowlordPlatform 2 2, EyeBulbGrotto 1 2",
            "WitherRuneShrine 3 3, BaronessArena 15 15, HiveNest 9 9, BaronCastle 6 7, BaronessHouse 9 9, PowerRuneShrine 3 3",
            "CottonCandyTower 4 4, GingerbreadHouse 4 4, GingerbirdAviary 4 4, CandyLottoPlatform 6 6, InfestedCandyCane 5 5, GyroPlatform 9 9",
            "CelevianLottoBalloon 4 4, ToyTower 5 5, CompassRuneShrine 3 3, CreeperHQ 11 11, CreeponianLottoStand 3 3, ExplosivesTower 3 3",
            "CreeponiaBank 5 5, CrystalExtensionStation 5 5, CrystalLottoOverlook 4 4, PowerStation 3 3, CrystalTradingPost 4 4",
            "BlueCrystalTransferHut 5 5, GreenCrystalTransferHut 5 5, PurpleCrystalTransferHut 5 5, RedCrystalTransferHut 5 5",
            "WhiteCrystalTransferHut 5 5, YellowCrystalTransferHut 5 5, ArocknidCave 7 7, ChargingStation 7 7, KrorPillars 7 2",
            "DeepLottoShelter 6 6, PrimordialShrine 2 5, CrusiliskCave 4 9, MerkyreTower 7 7, ArkzyneOutpost 7 7, LottoCage 2 2",
            "DustopianVillage 17 11, FloroCastle 12 12, GardenCastle 17 10, LottoSkyFlower 3 3, WizardFlower 5 5, DayseeFlower 6 6",
            "KineticRuneShrine 3 3, HauntedMaze 12 7, HauntedLottoRock 4 4, FacelessTree 4 4, StormRuneShrine 3 3, DawnlightDungeon 9 4",
            "FloatingLottoFountain 3 3, GuardianTower 14 14, StrikeRuneShrine 3 3, IroMaze 19 23, ChargingPads 8 8, ProfessorsLab 8 5",
            "IroPillar 3 3, EnforcerTower 5 5, MechyonTemple 5 5, IroPassage1 6 9, IroPassage2 8 7, EnergyRuneShrine 3 3, AquaticCastle 13 10",
            "DrownedLottoStand 5 5, DracyonFountain 3 3, HydroPlatform 3 3, WaterRuneShrine 3 3, LelyetianTower 6 6, ZhinxEnclave 5 5",
            "ParaviteHive 6 6, BoneyDungeon 4 4, GrawPillar 2 2, LunarAtom 5 5, LunarLottoPlatform 5 5, LunarFoodMarket 6 4",
            "LunarHerbalHouse 5 5, SpellbinderHouse 9 7, LunaradeStand 3 3, LunarBank 10 9, LunarFountain 9 9, SpaceArena 10 10",
            "LunarCreationPlatform 4 4, ZargPlanetoid 11 12, LunarMaze 8 8, LunarPrison 18 10, LunarGarden 8 8, ObserversEye 4 4",
            "LunarRuneShrine 3 3, HauntedCastle 20 14, Fungshroom 8 8, GorbVillage 22 9, MysticLottoShroom 4 4, MushroomSpiderCave 7 7",
            "MysticPortalPlatform 6 4, RunicArena 7 7, DistortionRuneShrine 3 3, KaiyuTemple 21 24, SkeletalArmyArena 14 11, JungleLottoHut 4 4",
            "OpteryxNest 4 4, DiocusDen 13 14, IosaurDen 13 14, SpinoledonDen 13 14, LifeRuneShrine 3 3, ClunkheadArena 11 9, RunicTower 4 4",
            "SpectralCage 8 5, RuneRandomisationStation 6 6, RuneTemplarBunker 7 7, CraexxeusTower 19 19, WhitewashingStation 6 6",
            "DivinePlatform 6 6, ArcWizardCheckpoint 6 6, SoulscorneAmbush 6 6, StrangeShrine 6 6, ShyreDecoration1 6 6, ShyreDecoration2 6 6",
            "ShyreDecoration3 6 6, LightwalkerDungeon 7 7, LuxocronDungeon 7 7, ShyreTrollDungeon 7 7, EnigmaStation 5 5, ControlTower 5 5",
            "CellTower 5 5, ObservationTower 7 9, DestroyedStore1 7 7, DestroyedStore2 7 7, ExoidPlatform 7 7, VoxxulonBeacon 7 7",
            "NightwingIsland 2 2, VoxLottoOutpost 4 4, PoisonRuneShrine 3 3, AmphibiyteCove 8 8, RuinedTeleporterFrame 5 7, WindRuneShrine 3 3",
            "NethengeicPit 7 7, FireRuneShrine 3 3");

    /**
     * How often a predicted structure was really there in testing (2500 chunks of each dimension): the terrain decides
     * whether a hit is built. Structures not listed were there nearly every time; a few never came up, and the
     * Crystevia buildings and the Shyrelands dungeons share one check, so one rating covers each of those sets.
     */
    private static final Map<String, Reliability> RELIABILITY = reliabilities(
            Reliability.MEDIUM, "NethengeicPit BaronCastle BaronessHouse CottonCandyTower GyroPlatform ToyTower CreeperHQ CreeponiaBank"
                    + " BlueCrystalTransferHut GreenCrystalTransferHut PurpleCrystalTransferHut RedCrystalTransferHut WhiteCrystalTransferHut"
                    + " YellowCrystalTransferHut KrorPillars PrimordialShrine IroPillar HydroPlatform HauntedCastle MushroomSpiderCave RunicArena"
                    + " SkeletalArmyArena SpectralCage RuneRandomisationStation VoxLottoOutpost",
            Reliability.LOW, "WindRuneShrine FireRuneShrine HiveNest DustopianVillage GardenCastle LottoSkyFlower"
                    + " GorbVillage MysticLottoShroom MysticPortalPlatform ClunkheadArena ControlTower CellTower ObservationTower"
                    + " DestroyedStore1 DestroyedStore2 ExoidPlatform VoxxulonBeacon",
            // The guardian tower's check looks at the wrong block (its x in place of its z), so it hardly ever builds; the cove
            // wants sand under the sea's surface block, which is water
            Reliability.VERY_LOW, "AmphibiyteCove GuardianTower OpteryxNest",
            Reliability.UNKNOWN, "FloroCastle ChargingPads AquaticCastle DrownedLottoStand");

    private AoAStructurePrediction() {
    }

    public static void register() {
        try {
            // Each entry is "<config field>[/<field it rolls>]: <what a hit does>", the config fields without their
            // "SpawnChance". A hit does, in order: xN and zN set the spot to the chunk's corner plus nextInt(N), _N is
            // another nextInt(N) (a height), a name is the structure generated there (@dx,dz: that much further), and
            // (a | b) picks one of its alternatives with nextInt(count).
            List<Chain> chains = Arrays.asList(
                    dimension("Abyss", "abyss", "ead278fb18c9fbeb", NO_PRELUDE,
                            group("illusionTree: x11 z10 IllusionTree", "jaweHut: x16 z16 JaweHut", "fleshTemple: x16 z16 FleshTemple",
                                    "abyssalLottoHut: x16 z16 AbyssalLottoHut", "shadowlordPlatform: x16 z16 ShadowlordPlatform"),
                            group("eyeBulbGrotto: x16 z16 EyeBulbGrotto"),
                            group("witherRuneShrine: x16 z16 WitherRuneShrine")),
                    dimension("Barathos", "barathos", "692aa885d55930fc", NO_PRELUDE,
                            group("baronessArena: BaronessArena", "hiveNest: x10 z10 HiveNest", "baronCastle: x15 z14 BaronCastle",
                                    "baronessHouse: x10 z11 BaronessHouse"),
                            group("powerRuneShrine: x16 z16 PowerRuneShrine")),
                    dimension("Candyland", "candyland", "c948424c767d2659", NO_PRELUDE,
                            group("cottonCandyTower: x16 z16 CottonCandyTower", "gingerbreadHouse: x16 z16 GingerbreadHouse",
                                    "gingerbirdAviary: x16 z16 GingerbirdAviary", "candyLottoPlatform: x16 z16 CandyLottoPlatform",
                                    "infestedCandyCane: x16 z16 InfestedCandyCane")),
                    dimension("Celeve", "celeve", "da7548c7f3985a1f", NO_PRELUDE,
                            group("gyroPlatform: x11 z16 GyroPlatform", "celevianLottoBalloon: x16 z16 CelevianLottoBalloon",
                                    "toyTower: x16 z16 ToyTower"),
                            group("compassRuneShrine: x16 z16 CompassRuneShrine")),
                    dimension("Creeponia", "creeponia", "6d86f6e5656ef259", NO_PRELUDE,
                            group("creeperHQ: x6 z6 CreeperHQ", "creeponianLottoStand: x16 z16 CreeponianLottoStand",
                                    "explosivesTower: x16 z16 ExplosivesTower", "creeponiaBank: x16 z16 CreeponiaBank")),
                    dimension("Crystevia", "crystevia", "346fd224d7a2f73e", NO_PRELUDE,
                            group("crystalBuilding: x16 z16 _80 (CrystalExtensionStation | CrystalLottoOverlook | PowerStation | CrystalTradingPost)"),
                            group("crystalTransferHut: x16 z16 _80 (BlueCrystalTransferHut | GreenCrystalTransferHut | PurpleCrystalTransferHut"
                                    + " | RedCrystalTransferHut | WhiteCrystalTransferHut | YellowCrystalTransferHut)")),
                    dimension("Deeplands", "deeplands", "9b40be784c37a726", NO_PRELUDE,
                            group("arocknidCave: x15 z15 ArocknidCave", "chargingStation: x15 z15 ChargingStation", "krorPillars: x15 z16 KrorPillars",
                                    "deepLottoShelter: x16 z16 DeepLottoShelter")),
                    dimension("Dustopia", "dustopia", "06bbf1dae723057b", NO_PRELUDE,
                            group("primordialShrine: x16 z16 PrimordialShrine", "crusiliskCave: x16 z10 CrusiliskCave",
                                    "merkyreTower: x15 z15 MerkyreTower", "arkzyneOutpost: x15 z15 ArkzyneOutpost", "lottoCage: x16 z16 LottoCage",
                                    "dustopianVillage: z7 DustopianVillage")),
                    dimension("Gardencia", "gardencia", "c8b465cf1ec93725", random -> lakes(random, 2),
                            group("floroCastle: x5 z5 FloroCastle", "gardenCastle: z9 GardenCastle", "lottoSkyFlower: x16 z16 LottoSkyFlower",
                                    "wizardFlower: x16 z16 WizardFlower", "dayseeFlower: x16 z16 DayseeFlower"),
                            group("kineticRuneShrine: x16 z16 KineticRuneShrine")),
                    dimension("Greckon", "greckon", "107f1ff358a67465", AoAStructurePrediction::greckonLake,
                            group("hauntedMaze: x5 z14 HauntedMaze", "hauntedLottoRock: x16 z16 HauntedLottoRock",
                                    "facelessTree: x16 z16 FacelessTree"),
                            group("stormRuneShrine: x16 z16 StormRuneShrine")),
                    dimension("Haven", "haven", "e3231882c4bd7bc8", NO_PRELUDE,
                            group("dawnlightDungeon: x10 z16 DawnlightDungeon", "floatingLottoFountain: x16 z16 FloatingLottoFountain",
                                    "guardianTower: GuardianTower"),
                            group("strikeRuneShrine: x16 z16 StrikeRuneShrine")),
                    dimension("Iromine", "iromine", "8b46d1b1ae128d79", NO_PRELUDE,
                            group("iroMaze: IroMaze", "chargingPads: x13 z13 ChargingPads", "professorsLab: x13 z16 ProfessorsLab",
                                    "iroPillar: x16 z16 IroPillar",
                                    "iroPassage: (x16 z16 EnforcerTower | x16 z16 MechyonTemple | x16 z10 IroPassage1 | x13 z14 IroPassage2)"),
                            group("energyRuneShrine: x16 z16 EnergyRuneShrine")),
                    dimension("LBorean", "lborean", "8e37bf0c248c2602", random -> lakes(random, 8),
                            // The lotto stand rolls the castle's chance, as AoA has it
                            group("aquaticCastle: x6 z5 AquaticCastle", "drownedLottoStand/aquaticCastle: x16 z16 DrownedLottoStand",
                                    "dracyonFountain: x16 z16 DracyonFountain", "hydroPlatform: x16 z16 HydroPlatform"),
                            group("waterRuneShrine: x16 z16 WaterRuneShrine")),
                    dimension("Lelyetia", "lelyetia", "c2f822b5c1ca075f", NO_PRELUDE,
                            group("lelyetianTower: x16 z16 LelyetianTower", "zhinxEnclave: x16 z16 ZhinxEnclave", "paraviteHive: x16 z16 ParaviteHive",
                                    "boneyDungeon: x16 z16 BoneyDungeon", "grawPillar: x16 z16 GrawPillar")),
                    dimension("Lunalus", "lunalus", "5f9708cf5c690d10", AoAStructurePrediction::lunarIslands,
                            // The village is all its buildings; the observer's eye rolls the garden's chance
                            group("lunarVillage: LunarAtom@60,14 LunarLottoPlatform@85,29 LunarFoodMarket@35,0 LunarHerbalHouse@15,5"
                                            + " SpellbinderHouse@47,22 LunaradeStand@28,22 LunarBank@0,12 LunarFountain@30,14",
                                    "spaceArena: x9 z8 SpaceArena", "lunarCreationPlatform: x16 z16 LunarCreationPlatform",
                                    "zargPlanetoid: x7 z5 ZargPlanetoid", "lunarMaze: x12 z12 LunarMaze", "lunarPrison: z9 LunarPrison",
                                    "lunarGarden: x13 z13 LunarGarden", "observersEye/lunarGarden: x16 z16 ObserversEye"),
                            group("lunarRuneShrine: x16 z16 LunarRuneShrine")),
                    dimension("Mysterium", "mysterium", "0e1b258adb92a7b7", NO_PRELUDE,
                            group("hauntedCastle: HauntedCastle", "fungshroom: x13 z13 Fungshroom", "gorbVillage: z10 GorbVillage",
                                    "mysticLottoShroom: x16 z16 MysticLottoShroom", "mushroomSpiderCave: x15 z15 MushroomSpiderCave",
                                    "mysticPortalPlatform: x16 z16 MysticPortalPlatform", "runicArena: x16 z16 RunicArena"),
                            group("distortionRuneShrine: x16 z16 DistortionRuneShrine")),
                    dimension("Precasia", "precasia", "c1619534935c441b", NO_PRELUDE,
                            group("kaiyuTemple: KaiyuTemple", "skeletalArmyArena: z7 SkeletalArmyArena", "jungleLottoHut: x16 z16 JungleLottoHut",
                                    "opteryxNest: x16 z16 OpteryxNest"),
                            group("precasianDen: x2 _15 (DiocusDen | IosaurDen | SpinoledonDen)"),
                            group("lifeRuneShrine: x16 z16 LifeRuneShrine")),
                    dimension("Runandor", "runandor", "d62d072986cf5589", NO_PRELUDE,
                            group("clunkheadArena: x6 z10 ClunkheadArena", "runicTower: x16 z16 RunicTower", "spectralCage: x13 z16 SpectralCage",
                                    "runeRandomisationStation: x16 z16 RuneRandomisationStation", "runeTemplarBunker: x16 z16 RuneTemplarBunker")),
                    dimension("Shyrelands", "shyrelands", "3d340d9cb66a00a0", NO_PRELUDE,
                            group("craexxeusTower: CraexxeusTower@3,3", "whitewashingStation: WhitewashingStation",
                                    "shyreDecoration: (DivinePlatform | ArcWizardCheckpoint | SoulscorneAmbush | StrangeShrine | ShyreDecoration1"
                                            + " | ShyreDecoration2 | ShyreDecoration3)"),
                            group("shyreDungeon: (x10 z4 LightwalkerDungeon | x15 z15 LuxocronDungeon | z15 ShyreTrollDungeon)")),
                    dimension("VoxPonds", "voxPonds", "04e3a18953276550", AoAStructurePrediction::lampPost,
                            group("enigmaStation: x16 z16 EnigmaStation", "controlTower: x16 z16 ControlTower", "cellTower: x16 z16 CellTower",
                                    "observationTower: x14 z10 ObservationTower",
                                    "voxBuilding: (DestroyedStore1 | DestroyedStore2 | ExoidPlatform | VoxxulonBeacon)",
                                    "nightwingIsland: x16 z16 NightwingIsland", "voxLottoOutpost: x16 z16 VoxLottoOutpost"),
                            group("poisonRuneShrine: x16 z16 PoisonRuneShrine")),
                    vanillaDimension(0, "overworld", "97e2e604b85fc506", oreVeins(OVERWORLD_ORES, OVERWORLD_ORE_HEIGHTS, false), "overworld.OverworldGen",
                            group("amphibiyteCove ocean: x13 z12 AmphibiyteCove"),
                            group("ruinedTeleporterFrame: x16 z15 RuinedTeleporterFrame"),
                            group("windRuneShrine: x16 z16 WindRuneShrine")),
                    vanillaDimension(-1, "nether", "a730d501ae1a2559", oreVeins(new String[]{"emberstone"}, new int[]{120}, true), "nether.NetherGen",
                            group("nethengeicPit: x14 z14 NethengeicPit"),
                            group("fireRuneShrine: x16 z16 FireRuneShrine")));
            for (Chain chain : chains) {
                chain.register();
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Advent of Ascension", e);
        }
    }

    @SafeVarargs
    private static Chain dimension(String name, String category, String testedLogic, Prelude prelude, List<Entry>... groups)
            throws ReflectiveOperationException {
        String generator = PACKAGE + "dimension." + name.toLowerCase() + ".ChunkGen" + name;
        List<String> methods = new ArrayList<>(Collections.singletonList(generator + "#func_185931_b"));
        if (name.equals("Lunalus")) {
            methods.add(PACKAGE + "structure.lunalus.LunarIsland1#build");
            methods.add(PACKAGE + "structure.lunalus.LunarIsland2#build");
        }
        return new Chain(category, testedLogic, methods, prelude, false,
                world -> generator.equals(world.getChunkProvider().chunkGenerator.getClass().getName()), groups);
    }

    /**
     * The overworld's and the nether's structures: AoA's IWorldGenerator, which gets Forge's chunk random
     */
    @SafeVarargs
    private static Chain vanillaDimension(int dimension, String category, String testedLogic, Prelude prelude, String generator,
                                          List<Entry>... groups) throws ReflectiveOperationException {
        String type = PACKAGE + "dimension." + generator;
        List<String> methods = Arrays.asList(PACKAGE + "dimension.WorldGen#generate", type + "#generate", type + "#doOreGen", type + "#doStructureGen");
        return new Chain(category, testedLogic, methods, prelude, true, world -> world.provider.getDimension() == dimension, groups);
    }

    private static List<Entry> group(String... entries) {
        List<Entry> group = new ArrayList<>();
        for (String entry : entries) {
            group.add(new Entry(entry));
        }
        return group;
    }

    private static final Prelude NO_PRELUDE = random -> {
    };

    /**
     * Water lakes at random spots, which draw the same however the terrain is (vanilla WorldGenLakes, as long as the
     * spot isn't in the void)
     */
    private static void lakes(Random random, int count) {
        for (int i = 0; i < count; i++) {
            random.nextInt(16);
            random.nextInt(16);
            lake(random);
        }
    }

    private static void lake(Random random) {
        int blobs = random.nextInt(4) + 4;
        for (int i = 0; i < blobs * 6; i++) {
            random.nextDouble();
        }
    }

    /**
     * Greckon's lake: 1 in 4 chunks, at a random height; below 5 it doesn't start
     */
    private static void greckonLake(Random random) {
        if (random.nextInt(4) == 0) {
            random.nextInt(16);
            random.nextInt(16);
            if (random.nextInt(128) > 4) {
                lake(random);
            }
        }
    }

    /**
     * Vox Ponds' lamp posts: 1 in 6 chunks, hanging or standing, built without drawing anything
     */
    private static void lampPost(Random random) {
        if (random.nextInt(6) == 0) {
            random.nextInt(16);
            random.nextInt(16);
            random.nextBoolean();
        }
    }

    /**
     * Lunalus' two layers of floating islands, each in half the chunks; an island's build draws for its orb
     */
    private static void lunarIslands(Random random) {
        for (int layer = 0; layer < 2; layer++) {
            if (random.nextBoolean()) {
                random.nextInt(4);
                random.nextInt(4);
                random.nextInt(9);
                random.nextBoolean();
                if (random.nextInt(10) == 0) {
                    random.nextInt(5);
                }
            }
        }
    }

    private static final String[] OVERWORLD_ORES = {"amethyst", "rosite", "limonite", "runium", "jade", "sapphire"};
    private static final int[] OVERWORLD_ORE_HEIGHTS = {17, 31, 60, 128, 13, 8};

    /**
     * The ore veins AoA places before its structures: in the overworld up to a random number of veins of each ore
     * (redrawn on every pass of the loop), in the nether a fixed number
     */
    private static Prelude oreVeins(String[] ores, int[] heights, boolean fixedCount) throws ReflectiveOperationException {
        Reflect[] configs = new Reflect[ores.length];
        for (int ore = 0; ore < ores.length; ore++) {
            configs[ore] = Reflect.staticObject(ORE_CONFIG, ores[ore]);
        }
        return random -> {
            for (int ore = 0; ore < ores.length; ore++) {
                Reflect config = configs[ore];
                int veins = config.integer(fixedCount ? "veinsPerChunk" : "maxVeinsPerChunk");
                int min = config.integer("minOresPerVein");
                int max = config.integer("maxOresPerVein");
                if (fixedCount) {
                    for (int i = 0; i < veins; i++) {
                        vein(random, heights[ore], min, max);
                    }
                } else if (veins > 0) {
                    for (int i = 0; i < random.nextInt(veins); i++) {
                        vein(random, heights[ore], min, max);
                    }
                }
            }
        };
    }

    /**
     * One ore vein: its spot, its size, and vanilla WorldGenMinable's draws for that many blocks
     */
    private static void vein(Random random, int heights, int min, int max) {
        random.nextInt(16);
        random.nextInt(heights);
        random.nextInt(16);
        int blocks = Math.max(min, random.nextInt(max) + 1);
        random.nextFloat();
        random.nextInt(3);
        random.nextInt(3);
        for (int i = 0; i < blocks; i++) {
            random.nextDouble();
        }
    }

    private static Map<String, Reliability> reliabilities(Object... tiers) {
        Map<String, Reliability> reliabilities = new HashMap<>();
        for (int i = 0; i < tiers.length; i += 2) {
            for (String name : ((String) tiers[i + 1]).split(" ")) {
                reliabilities.put(name, (Reliability) tiers[i]);
            }
        }
        return reliabilities;
    }

    private static Map<String, int[]> centres(String... lines) {
        Map<String, int[]> centres = new HashMap<>();
        for (String line : lines) {
            for (String entry : line.split(",\\s*")) {
                String[] parts = entry.trim().split("\\s+");
                centres.put(parts[0], new int[]{Integer.parseInt(parts[1]), Integer.parseInt(parts[2])});
            }
        }
        return centres;
    }

    @FunctionalInterface
    private interface Prelude {

        void roll(Random random) throws ReflectiveOperationException;

    }

    /**
     * One dimension's populate: what it rolls before the structures, then the structures' groups in order
     */
    private static final class Chain {

        private final Object config;
        private final String testedLogic;
        private final String[] methods;
        private final Prelude prelude;
        private final boolean forgeRandom;
        private final Predicate<WorldServer> where;
        private final List<List<Entry>> groups;

        @SafeVarargs
        Chain(String category, String testedLogic, List<String> methods, Prelude prelude, boolean forgeRandom, Predicate<WorldServer> where,
              List<Entry>... groups) throws ReflectiveOperationException {
            config = Class.forName(STRUCTURE_CONFIG).getField(category).get(null);
            this.testedLogic = testedLogic;
            this.methods = methods.toArray(new String[0]);
            this.prelude = prelude;
            this.forgeRandom = forgeRandom;
            this.where = where;
            this.groups = Arrays.asList(groups);
            for (List<Entry> group : this.groups) {
                for (Entry entry : group) {
                    entry.resolve(config);
                }
            }
        }

        void register() {
            for (int group = 0; group < groups.size(); group++) {
                for (Entry entry : groups.get(group)) {
                    for (Map.Entry<String, Integer> structure : entry.reach.entrySet()) {
                        register(structure.getKey(), structure.getValue(), entry, group);
                    }
                }
            }
        }

        private void register(String name, int reach, Entry entry, int group) {
            String id = MOD_ID + ":" + name;
            // Decorations that aren't recorded aren't predicted either
            if (RetroLocaterConfig.isGeneratorDisabled(id, "")) {
                return;
            }
            int[] centre = CENTRES.get(name);
            Predictions.define(id).reach(reach).matchDistance(16 + Math.max(centre[0], centre[1])).reliability(RELIABILITY.getOrDefault(name, Reliability.HIGH))
                    .testedWith(MOD_ID, TESTED_VERSION).logic(testedLogic, methods)
                    .possibleIn(world -> where.test(world) && entry.isOn() && (entry.biomes == null || Predictions.mayHaveBiome(world, entry.biomes)))
                    .register((world, chunkX, chunkZ) -> predict(world, chunkX, chunkZ, name, group));
        }

        private Prediction predict(WorldServer world, int chunkX, int chunkZ, String name, int group) {
            if (!where.test(world)) {
                return Prediction.NONE;
            }
            try {
                long seed = world.getSeed();
                Random random;
                if (forgeRandom) {
                    random = ForgeChunkRandom.forChunk(seed, chunkX, chunkZ);
                } else {
                    random = new ReplayRandom(seed);
                    long xSeed = random.nextLong() / 2 * 2 + 1;
                    long zSeed = random.nextLong() / 2 * 2 + 1;
                    random.setSeed(chunkX * xSeed + chunkZ * zSeed ^ seed);
                }
                prelude.roll(random);
                int x = chunkX * 16 + 1;
                int z = chunkZ * 16 + 1;
                for (int rolled = 0; rolled < groups.size(); rolled++) {
                    for (Entry entry : groups.get(rolled)) {
                        if (!entry.hits(random, world, x, z)) {
                            continue;
                        }
                        Map<String, BlockPos> built = new HashMap<>();
                        run(entry.hit, random, x, z, x, z, built);
                        BlockPos position = built.get(name);
                        if (position != null) {
                            return Prediction.at(position);
                        }
                        // The rest of this group isn't rolled; later groups are rolled after the structure drew
                        return group > rolled ? Prediction.UNKNOWN : Prediction.NONE;
                    }
                }
                return Prediction.NONE;
            } catch (ReflectiveOperationException | IllegalArgumentException e) {
                return Prediction.NONE;
            }
        }

        private static void run(List<Token> tokens, Random random, int cornerX, int cornerZ, int x, int z, Map<String, BlockPos> built) {
            for (Token token : tokens) {
                switch (token.kind) {
                    case 'x':
                        x = cornerX + random.nextInt(token.bound);
                        break;
                    case 'z':
                        z = cornerZ + random.nextInt(token.bound);
                        break;
                    case '_':
                        random.nextInt(token.bound);
                        break;
                    case '(':
                        run(token.alternatives.get(random.nextInt(token.alternatives.size())), random, cornerX, cornerZ, x, z, built);
                        break;
                    default:
                        int[] centre = CENTRES.get(token.name);
                        built.put(token.name, new BlockPos(x + token.dx + centre[0], 0, z + token.dz + centre[1]));
                }
            }
        }

    }

    /**
     * One structure roll: "<config field>[/<field it rolls>][ ocean]: <tokens>"
     */
    private static final class Entry {

        private final String guardName;
        private final String rollName;
        private final Predicate<Biome> biomes;
        private final List<Token> hit;
        /**
         * The structures a hit can generate, with how far (in blocks) from the chunk's corner each can be centred
         */
        private final Map<String, Integer> reach = new LinkedHashMap<>();
        private Object config;
        private Field guard;
        private Field roll;

        Entry(String spec) {
            String[] parts = spec.split(":", 2);
            String[] header = parts[0].trim().split("\\s+");
            String[] fields = header[0].split("/");
            guardName = fields[0] + "SpawnChance";
            rollName = fields[fields.length - 1] + "SpawnChance";
            biomes = header.length > 1 && header[1].equals("ocean") ? OCEANS : null;
            Matcher matcher = TOKEN.matcher(parts[1]);
            List<String> words = new ArrayList<>();
            while (matcher.find()) {
                words.add(matcher.group());
            }
            int[] next = {0};
            hit = parse(words, next);
            measure(hit, 0, 0);
        }

        void resolve(Object config) throws NoSuchFieldException {
            this.config = config;
            guard = config.getClass().getField(guardName);
            roll = config.getClass().getField(rollName);
        }

        /**
         * Whether the structure is rolled at all: its chance isn't switched off in AoA's config
         */
        boolean isOn() {
            try {
                return guard.getInt(config) > 0;
            } catch (IllegalAccessException e) {
                return false;
            }
        }

        boolean hits(Random random, WorldServer world, int x, int z) throws IllegalAccessException {
            if (biomes != null && !biomes.test(Predictions.biomeAt(world, x, z))) {
                return false;
            }
            return guard.getInt(config) > 0 && random.nextInt(roll.getInt(config)) == 0;
        }

        private static List<Token> parse(List<String> words, int[] next) {
            List<Token> tokens = new ArrayList<>();
            while (next[0] < words.size()) {
                String word = words.get(next[0]);
                if (word.equals("|") || word.equals(")")) {
                    break;
                }
                next[0]++;
                if (word.equals("(")) {
                    List<List<Token>> alternatives = new ArrayList<>();
                    do {
                        alternatives.add(parse(words, next));
                    } while (words.get(next[0]++).equals("|"));
                    tokens.add(new Token(alternatives));
                } else if (Character.isUpperCase(word.charAt(0))) {
                    Matcher place = PLACE.matcher(word);
                    if (!place.matches()) {
                        throw new IllegalArgumentException(word);
                    }
                    tokens.add(new Token(place.group(1), place.group(2) == null ? 0 : Integer.parseInt(place.group(2)),
                            place.group(3) == null ? 0 : Integer.parseInt(place.group(3))));
                } else {
                    tokens.add(new Token(word.charAt(0), Integer.parseInt(word.substring(1))));
                }
            }
            return tokens;
        }

        private void measure(List<Token> tokens, int maxX, int maxZ) {
            for (Token token : tokens) {
                if (token.kind == 'x') {
                    maxX = token.bound - 1;
                } else if (token.kind == 'z') {
                    maxZ = token.bound - 1;
                } else if (token.kind == '(') {
                    for (List<Token> alternative : token.alternatives) {
                        measure(alternative, maxX, maxZ);
                    }
                } else if (token.name != null) {
                    int[] centre = CENTRES.get(token.name);
                    reach.put(token.name, 1 + Math.max(maxX + token.dx + centre[0], maxZ + token.dz + centre[1]));
                }
            }
        }

    }

    private static final class Token {

        final char kind;
        final int bound;
        final String name;
        final int dx;
        final int dz;
        final List<List<Token>> alternatives;

        Token(char kind, int bound) {
            this(kind, bound, null, 0, 0, null);
        }

        Token(String name, int dx, int dz) {
            this('N', 0, name, dx, dz, null);
        }

        Token(List<List<Token>> alternatives) {
            this('(', 0, null, 0, 0, alternatives);
        }

        private Token(char kind, int bound, String name, int dx, int dz, List<List<Token>> alternatives) {
            this.kind = kind;
            this.bound = bound;
            this.name = name;
            this.dx = dx;
            this.dz = dz;
            this.alternatives = alternatives;
        }

    }

}
