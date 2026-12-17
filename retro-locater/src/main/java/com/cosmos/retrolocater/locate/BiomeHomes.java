package com.cosmos.retrolocater.locate;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.DimensionType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.Loader;

import javax.annotation.Nullable;
import java.io.File;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Which dimension a biome belongs to, for vanilla and popular mods. There is no general way to ask a dimension
 * which biomes it has, so this is a built-in table (layered with optional user overrides from
 * {@code config/retrolocater_biome_homes.json}), checked against each mod's dimensions by sampling them.
 * Dimensions are known by their normalized DimensionType name, which unlike their number doesn't change with configs.
 */
public final class BiomeHomes {

    public static final String OVERWORLD = "overworld";
    /**
     * Known by WorldProvider#isNether rather than by name: Biomes O' Plenty registers its own nether type
     */
    public static final String NETHER = "nether";
    public static final String END = "the_end";
    /**
     * Not in this world: the superflat void outside its own preset, Biomes O' Plenty's overworld biomes outside its
     * world type, or explicitly hidden via biome_homes JSON override
     */
    private static final String NOWHERE = "";

    private static final String BOP_WORLD_TYPE = "BIOMESOP";

    /**
     * Mods whose biomes all belong to one of their own dimensions, by normalized DimensionType name
     */
    private static final Map<String, String> MOD_DIMENSIONS = new HashMap<>();
    /**
     * Mods whose biomes all belong to a dimension other mods add biomes to as well
     */
    private static final Map<String, String> MOD_HOMES = new HashMap<>();
    /**
     * Biome id prefixes, for mods whose biomes another mod registers under its own namespace
     */
    private static final Map<String, String> PREFIX_DIMENSIONS = new HashMap<>();
    /**
     * Mods with a single-biome dimension per biome, named like the biome
     */
    private static final Set<String> SELF_NAMED_DIMENSIONS = new HashSet<>();
    private static final Map<String, String> BIOME_DIMENSIONS = new HashMap<>();
    /**
     * Mod dimensions whose biomes are all in this table: only those are listed there
     */
    private static final Set<String> FULLY_KNOWN = new HashSet<>();
    /**
     * Registered, but never placed by their dimension's biome map. Listed in that dimension all the same
     */
    private static final Set<String> NEVER_GENERATED = new HashSet<>();
    /**
     * Generated, but not on the biome map searches read (underground), so they can't be found
     */
    private static final Set<String> UNLOCATABLE = new HashSet<>();

    @Nullable
    private static Field bopHellBiomesOption;
    @Nullable
    private static volatile File configFile;
    private static volatile BiomeHomesOverrides overrides = BiomeHomesOverrides.EMPTY;

    static {
        MOD_DIMENSIONS.put("twilightforest", "twilight_forest");
        MOD_DIMENSIONS.put("thebetweenlands", "betweenlands");
        MOD_DIMENSIONS.put("atum", "atum");
        MOD_DIMENSIONS.put("aether_legacy", "aetheri");
        MOD_DIMENSIONS.put("erebus", "erebus");
        MOD_DIMENSIONS.put("midnight", "midnight");
        MOD_DIMENSIONS.put("theaurorian", "theaurorian");
        MOD_DIMENSIONS.put("landsoficaria", "loi");
        MOD_DIMENSIONS.put("tropicraft", "tropics");
        FULLY_KNOWN.addAll(MOD_DIMENSIONS.values());
        // Advent of Ascension: aoa3:abyss is the only biome of the abyss dimension, and so on
        SELF_NAMED_DIMENSIONS.add("aoa3");
        // Stygian End gives the end a biome map, its two biomes among the vanilla one
        MOD_HOMES.put("stygian", END);
        MOD_HOMES.put("traverse", OVERWORLD);
        MOD_HOMES.put("defiledlands", OVERWORLD);
        MOD_HOMES.put("vampirism", OVERWORLD);
        MOD_HOMES.put("suikecherry", OVERWORLD);
        // NetherEx and Unseen's Nether Backport add biomes in the nether
        MOD_HOMES.put("netherex", NETHER);
        MOD_HOMES.put("nb", NETHER);

        BIOME_DIMENSIONS.put("minecraft:hell", NETHER);
        BIOME_DIMENSIONS.put("minecraft:sky", END);
        BIOME_DIMENSIONS.put("minecraft:void", NOWHERE);
        // AbyssalCraft: four dimensions, three of them with a single biome; its darklands are in the overworld
        for (String biome : Arrays.asList("dreadlands", "dreadlands_forest", "dreadlands_mountains", "purified_dreadlands")) {
            BIOME_DIMENSIONS.put("abyssalcraft:" + biome, "the_dreadlands");
        }
        FULLY_KNOWN.add("the_dreadlands");
        BIOME_DIMENSIONS.put("abyssalcraft:abyssal_wastelands", "the_abyssal_wasteland");
        BIOME_DIMENSIONS.put("abyssalcraft:omothol", "omothol");
        BIOME_DIMENSIONS.put("abyssalcraft:dark_realm", "the_dark_realm");
        for (String biome : Arrays.asList("darklands", "darklands_forest", "darklands_plains", "darklands_hills", "darklands_mountains",
                "coralium_infested_swamp")) {
            BIOME_DIMENSIONS.put("abyssalcraft:" + biome, OVERWORLD);
        }
        // Biomes O' Plenty replaces the nether's biomes in every world type (unless Nether API, see bopNetherNeedsWorldType), but
        // its overworld biomes only come with its own
        for (String biome : Arrays.asList("corrupted_sands", "fungi_forest", "phantasmagoric_inferno", "undergarden", "visceral_heap")) {
            BIOME_DIMENSIONS.put("biomesoplenty:" + biome, NETHER);
        }
        BIOME_DIMENSIONS.put("iceandfire:glacier", OVERWORLD);
        // Thaumcraft 6 only generates its magical forest; the eerie and eldritch biomes are registered but unused
        MOD_HOMES.put("thaumcraft", OVERWORLD);
        NEVER_GENERATED.add("thaumcraft:eerie");
        NEVER_GENERATED.add("thaumcraft:eldritch");
        // Tropicraft 7.1.9: these never come out of its biome map (sampled over 48000 blocks); only its tropics, ocean, beach,
        // river and rainforest mountains do
        for (String biome : Arrays.asList("tc_tropics_kelp_forest", "tc_tropics_rainforest_plains", "tc_tropics_rainforest_hills",
                "tc_tropics_rainforest_island_mountains", "tc_tropics_lake")) {
            NEVER_GENERATED.add("tropicraft:" + biome);
        }
        // BetterNether 0.1.8 has no biomes of its own; Nether API registers them for it, in the nether
        PREFIX_DIMENSIONS.put("nether_api:betternether_", NETHER);
        // BetterEnd Forge Backport (through Nether API): the end's outer islands. Its cave biomes are underground and
        // not on the biome map, so they can't be searched for
        MOD_HOMES.put("betterendforge", END);
        for (String cave : Arrays.asList("end_cave", "empty_end_cave", "jade_cave", "empty_aurora_cave", "lush_aurora_cave", "empty_smaragdant_cave",
                "lush_smaragdant_cave")) {
            UNLOCATABLE.add("betterendforge:" + cave);
        }
    }

    private BiomeHomes() {
    }

    public static void initConfigDir(File configDir) {
        File file = new File(configDir, BiomeHomesOverrides.FILE_NAME);
        configFile = file;
        BiomeHomesOverrides.ensureTemplateExists(file);
        overrides = BiomeHomesOverrides.loadFile(file);
    }

    public static void reloadOverrides() {
        File file = configFile;
        if (file != null) {
            overrides = BiomeHomesOverrides.loadFile(file);
        }
    }

    static void setOverridesForTest(BiomeHomesOverrides testOverrides) {
        overrides = testOverrides == null ? BiomeHomesOverrides.EMPTY : testOverrides;
    }

    static String normalizeDimensionName(@Nullable String name) {
        if (name == null) {
            return "";
        }
        String trimmed = name.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if ("hell".equals(trimmed) || "the_nether".equals(trimmed)) {
            return NETHER;
        }
        if ("end".equals(trimmed)) {
            return END;
        }
        return trimmed;
    }

    /**
     * The dimension a biome belongs to, null when neither overrides nor the built-in table know
     */
    @Nullable
    public static String homeOf(Biome biome, WorldServer world) {
        ResourceLocation id = biome.getRegistryName();
        if (id == null) {
            return null;
        }
        return resolveHome(id.getNamespace(), id.getPath(), world.getWorldType().getName(), bopNetherNeedsWorldType());
    }

    @Nullable
    static String resolveHome(String rawNamespace, String rawPath, @Nullable String worldTypeName, boolean bopNetherNeedsWorldType) {
        String namespace = rawNamespace.toLowerCase(Locale.ROOT);
        String path = rawPath.toLowerCase(Locale.ROOT);
        String fullId = namespace + ":" + path;

        // 1. User / modpack JSON overrides always take precedence over the built-in table
        BiomeHomesOverrides custom = overrides;
        String home = custom.biomeDimensions.get(fullId);
        if (home != null) {
            return home;
        }
        home = custom.modDimensions.get(namespace);
        if (home == null) {
            home = custom.modHomes.get(namespace);
        }
        if (home != null) {
            return home;
        }
        if (custom.selfNamedDimensions.contains(namespace)) {
            return normalizeDimensionName(path);
        }

        // 2. Built-in table
        home = BIOME_DIMENSIONS.get(fullId);
        if (NETHER.equals(home) && "biomesoplenty".equals(namespace) && bopNetherNeedsWorldType
                && !BOP_WORLD_TYPE.equals(worldTypeName)) {
            return NOWHERE;
        }
        if (home != null) {
            return home;
        }
        home = MOD_DIMENSIONS.get(namespace);
        if (home == null) {
            home = MOD_HOMES.get(namespace);
        }
        if (home != null) {
            return home;
        }
        if (SELF_NAMED_DIMENSIONS.contains(namespace)) {
            return normalizeDimensionName(path);
        }
        for (Map.Entry<String, String> prefix : PREFIX_DIMENSIONS.entrySet()) {
            if (fullId.startsWith(prefix.getKey())) {
                return prefix.getValue();
            }
        }
        if ("biomesoplenty".equals(namespace)) {
            return BOP_WORLD_TYPE.equals(worldTypeName) ? OVERWORLD : NOWHERE;
        }
        // The rest of vanilla's biomes are the overworld's
        return "minecraft".equals(namespace) ? OVERWORLD : null;
    }

    /**
     * Registered, but never placed by their dimension's biome map
     */
    public static boolean neverGenerates(Biome biome) {
        if (biome.getRegistryName() == null) {
            return false;
        }
        return neverGeneratesId(biome.getRegistryName().toString());
    }

    static boolean neverGeneratesId(String rawId) {
        String id = rawId.toLowerCase(Locale.ROOT);
        return NEVER_GENERATED.contains(id) || overrides.neverGenerated.contains(id);
    }

    /**
     * Generated, but not where a search from the seed can find it
     */
    public static boolean isUnlocatable(Biome biome) {
        if (biome.getRegistryName() == null) {
            return false;
        }
        return isUnlocatableId(biome.getRegistryName().toString());
    }

    static boolean isUnlocatableId(String rawId) {
        String id = rawId.toLowerCase(Locale.ROOT);
        return UNLOCATABLE.contains(id) || overrides.unlocatable.contains(id);
    }

    /**
     * Nether API takes over the nether's biomes, and by default (its "World-Type Dependency (Nether)" option) only
     * places Biomes O' Plenty's nether biomes in Biomes O' Plenty's world type, like BOP does its overworld ones
     */
    private static boolean bopNetherNeedsWorldType() {
        if (!Loader.isModLoaded("nether_api")) {
            return false;
        }
        try {
            if (bopHellBiomesOption == null) {
                bopHellBiomesOption = Class.forName("git.jbredwards.nether_api.mod.common.config.NetherAPIConfig$BOP").getField("dependentBOPHellBiomes");
            }
            return bopHellBiomesOption.getBoolean(null);
        } catch (ReflectiveOperationException e) {
            // Nether API's default
            return true;
        }
    }

    public static String dimensionOf(WorldServer world) {
        DimensionType type = world.provider.getDimensionType();
        if (world.provider.isNether()) {
            return NETHER;
        }
        if (type == DimensionType.OVERWORLD) {
            return OVERWORLD;
        }
        return type == DimensionType.THE_END ? END : normalizeDimensionName(type.getName());
    }

    /**
     * Whether a biome may be in this dimension:
     * <ul>
     * <li>a mod dimension the table fully knows has only its own biomes</li>
     * <li>the overworld, the nether and the end have their own biomes and any the table doesn't know</li>
     * <li>any other dimension has whatever isn't known to belong to the nether, the end or a known mod dimension,
     * since many reuse the overworld's biomes</li>
     * </ul>
     */
    public static boolean mayBeIn(Biome biome, WorldServer world) {
        return mayBeInResolved(dimensionOf(world), homeOf(biome, world));
    }

    static boolean mayBeInResolved(String dimension, @Nullable String home) {
        if (NOWHERE.equals(home)) {
            return false;
        }
        if (FULLY_KNOWN.contains(dimension) || overrides.fullyKnownDimensions.contains(dimension)) {
            return dimension.equals(home);
        }
        if (OVERWORLD.equals(dimension) || NETHER.equals(dimension) || END.equals(dimension)) {
            return home == null || home.equals(dimension);
        }
        return home == null || OVERWORLD.equals(home) || home.equals(dimension);
    }

}
