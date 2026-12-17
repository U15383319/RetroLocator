package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.util.ModOwnerLookup;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.biome.WorldChunkManagerHell;
import net.minecraftforge.common.BiomeManager;

import javax.annotation.Nullable;
import java.io.File;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Which dimension a biome belongs to in 1.7.10 (vanilla and popular 1.7.10 mods).
 * Mirrors the 1.12.2 table design with case-insensitive matching for 1.7.10 mixed-case mod IDs.
 */
public final class BiomeHomes {

    public static final String OVERWORLD = "overworld";
    public static final String NETHER = "nether";
    public static final String END = "the_end";
    private static final String NOWHERE = "";

    private static final Set<String> BOP_OVERWORLD_WORLD_TYPES = new HashSet<>(Arrays.asList(
            "biomesop", "biomesop_large", "rwg", "rwg2", "rtg", "atg"));

    /**
     * Mods whose biomes all belong to one of their own dimensions (all keys lowercase).
     */
    private static final Map<String, String> MOD_DIMENSIONS = new HashMap<>();
    /**
     * Mods whose biomes all belong to a shared dimension (overworld / nether / end), all keys lowercase.
     */
    private static final Map<String, String> MOD_HOMES = new HashMap<>();
    /**
     * Mods with a single-biome dimension per biome, named after the biome (all keys lowercase).
     */
    private static final Set<String> SELF_NAMED_DIMENSIONS = new HashSet<>();
    /**
     * Galacticraft space addon mods whose biomes only belong to their own planet/moon dimensions, never Overworld/Nether/End.
     */
    private static final Set<String> SPACE_MODS = new HashSet<>();
    /**
     * Specific biome id (lowercase) -> dimension name (lowercase).
     */
    private static final Map<String, String> BIOME_DIMENSIONS = new HashMap<>();
    /**
     * Mod dimensions whose biomes are all in this table: only those are listed there.
     */
    private static final Set<String> FULLY_KNOWN = new HashSet<>();
    /**
     * Registered, but never placed by their dimension's biome map (lowercase biome id).
     */
    private static final Set<String> NEVER_GENERATED = new HashSet<>();
    /**
     * Generated outside the GenLayer biome map (e.g. node/ritual conversion), so seed search can't find them.
     */
    private static final Set<String> UNLOCATABLE = new HashSet<>();

    private static volatile Boolean bopInDefaultWorld;
    @Nullable
    private static volatile File configFile;
    private static volatile BiomeHomesOverrides overrides = BiomeHomesOverrides.EMPTY;

    private static volatile boolean gcReflectionChecked;
    @Nullable
    private static Class<?> gcWorldProviderSpace;
    @Nullable
    private static Method gcGetCelestialBody;
    @Nullable
    private static Method gcBodyGetName;
    @Nullable
    private static Class<?> gcWorldChunkManagerSpace;
    @Nullable
    private static Method gcChunkManagerGetBiome;

    static {
        // Dedicated single-dimension mods (dimension names verified from WorldProvider#getDimensionName)
        MOD_DIMENSIONS.put("twilightforest", "twilight_forest");
        MOD_DIMENSIONS.put("erebus", "erebus");
        MOD_DIMENSIONS.put("thebetweenlands", "betweenlands");
        MOD_DIMENSIONS.put("aether_legacy", "aether");
        MOD_DIMENSIONS.put("atum", "atum");
        MOD_DIMENSIONS.put("tropicraft", "tropics");
        MOD_DIMENSIONS.put("appliedenergistics2", "storage_cell");
        MOD_DIMENSIONS.put("aroma1997s dimension", "mining_world");
        MOD_DIMENSIONS.put("runicdungeons", "dungeon");
        MOD_DIMENSIONS.put("thaumichorizons", "pocket_plane");
        MOD_DIMENSIONS.put("toxiceverglades", "toxic_everglades");
        MOD_DIMENSIONS.put("lotr", "middleearth");
        FULLY_KNOWN.addAll(MOD_DIMENSIONS.values());

        // Single-biome-per-dimension mods
        SELF_NAMED_DIMENSIONS.add("divinerpg");
        SELF_NAMED_DIMENSIONS.add("nevermine");
        SELF_NAMED_DIMENSIONS.add("aoa3");

        // Galacticraft space addons: planets/moons never belong to Overworld/Nether/End
        SPACE_MODS.add("galaxyspace");
        SPACE_MODS.add("extraplanets");
        SPACE_MODS.add("galacticraftamunra");
        SPACE_MODS.add("moreplanets");

        // Shared-dimension mods
        MOD_HOMES.put("extrabiomesxl", OVERWORLD);
        MOD_HOMES.put("highlands", OVERWORLD);
        MOD_HOMES.put("rtg", OVERWORLD);
        MOD_HOMES.put("rwg", OVERWORLD);
        MOD_HOMES.put("rwg2", OVERWORLD);
        MOD_HOMES.put("atg", OVERWORLD);
        MOD_HOMES.put("buildcraft|energy", OVERWORLD);
        MOD_HOMES.put("buildcraft|core", OVERWORLD);
        MOD_HOMES.put("arsmagica2", OVERWORLD);
        // Et Futurum Requiem 1.7.10 adds the 4 1.16 Nether biomes
        MOD_HOMES.put("etfuturum", NETHER);
        MOD_HOMES.put("netherlicious", NETHER);
        // Hardcore Ender Expansion replaces the End biome
        MOD_HOMES.put("hardcoreenderexpansion", END);

        // Vanilla special biomes
        BIOME_DIMENSIONS.put("minecraft:hell", NETHER);
        BIOME_DIMENSIONS.put("minecraft:sky", END);

        // Aether II (1.7.10): Aether + separate Dungeons dimension
        BIOME_DIMENSIONS.put("aether:aether", "aether");
        BIOME_DIMENSIONS.put("aether:dungeons", "dungeons");
        FULLY_KNOWN.add("dungeons");

        // Thaumcraft 4: Magical Forest & Tainted Land are Overworld; Eerie is node-created; Eldritch is The Outer Lands
        BIOME_DIMENSIONS.put("thaumcraft:magical_forest", OVERWORLD);
        BIOME_DIMENSIONS.put("thaumcraft:tainted_land", OVERWORLD);
        BIOME_DIMENSIONS.put("thaumcraft:eerie", OVERWORLD);
        BIOME_DIMENSIONS.put("thaumcraft:eldritch", "the_outer_lands");
        FULLY_KNOWN.add("the_outer_lands");
        UNLOCATABLE.add("thaumcraft:eerie");

        // AbyssalCraft: 4 dimensions + Overworld Darklands
        for (String biome : Arrays.asList("dreadlands", "dreadlands_forest", "dreadlands_mountains", "purified_dreadlands")) {
            BIOME_DIMENSIONS.put("abyssalcraft:" + biome, "the_dreadlands");
        }
        FULLY_KNOWN.add("the_dreadlands");
        BIOME_DIMENSIONS.put("abyssalcraft:abyssal_wastelands", "the_abyssal_wasteland");
        BIOME_DIMENSIONS.put("abyssalcraft:omothol", "omothol");
        BIOME_DIMENSIONS.put("abyssalcraft:dark_realm", "the_dark_realm");
        for (String biome : Arrays.asList("darklands", "darklands_forest", "darklands_plains", "darklands_hills",
                "darklands_mountains", "coralium_infested_swamp")) {
            BIOME_DIMENSIONS.put("abyssalcraft:" + biome, OVERWORLD);
        }

        // Galacticraft Core & Planets
        BIOME_DIMENSIONS.put("galacticraftcore:moon", "moon");
        BIOME_DIMENSIONS.put("galacticraftcore:moonflat", "moon");
        BIOME_DIMENSIONS.put("galacticraftcore:space", "space_station");
        BIOME_DIMENSIONS.put("galacticraftmars:mars", "mars");
        BIOME_DIMENSIONS.put("galacticraftmars:marsflat", "mars");
        BIOME_DIMENSIONS.put("galacticraftmars:asteroids", "asteroids");
        FULLY_KNOWN.add("moon");
        FULLY_KNOWN.add("mars");
        FULLY_KNOWN.add("asteroids");
        FULLY_KNOWN.add("space_station");

        // GT++ Toxic Everglades (bundled inside GTNH gregtech jar)
        BIOME_DIMENSIONS.put("gregtech:toxic_everglades", "toxic_everglades");

        // Biomes O' Plenty Nether & End biomes (1.7.10 includes Polar Chasm in Nether and Spectral Garden in End)
        for (String netherBop : Arrays.asList("boneyard", "corrupted_sands", "fungi_forest",
                "phantasmagoric_inferno", "polar_chasm", "undergarden", "visceral_heap")) {
            BIOME_DIMENSIONS.put("biomesoplenty:" + netherBop, NETHER);
        }
        BIOME_DIMENSIONS.put("biomesoplenty:spectral_garden", END);

        // Tropicraft biomes registered but never placed by its biome map
        for (String biome : Arrays.asList("tc_tropics_kelp_forest", "tc_tropics_rainforest_plains",
                "tc_tropics_rainforest_hills", "tc_tropics_rainforest_island_mountains", "tc_tropics_lake")) {
            NEVER_GENERATED.add("tropicraft:" + biome);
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

    public static String dimensionOf(WorldServer world) {
        if (world.provider.dimensionId == 0) {
            return OVERWORLD;
        }
        if (world.provider.dimensionId == -1 || world.provider.isHellWorld) {
            return NETHER;
        }
        if (world.provider.dimensionId == 1) {
            return END;
        }
        // Galacticraft WorldProviderSpace#getDimensionName() returns a localized name (e.g. "火星" in zh_CN);
        // use CelestialBody#getName() for a stable language-independent dimension identifier.
        String spaceBody = galacticraftBodyName(world.provider);
        if (spaceBody != null && !spaceBody.trim().isEmpty()) {
            return normalizeDimensionName(spaceBody);
        }
        String name = world.provider.getDimensionName();
        return normalizeDimensionName(name, world.provider.dimensionId);
    }

    /**
     * Returns the single biome of single-biome WorldChunkManagers (vanilla WorldChunkManagerHell and
     * Galacticraft's WorldChunkManagerSpace used by Moon, Mars, Asteroids, and space addon planets), or null.
     */
    @Nullable
    public static BiomeGenBase singleBiomeOf(@Nullable WorldChunkManager manager) {
        if (manager == null) {
            return null;
        }
        if (manager instanceof WorldChunkManagerHell) {
            return manager.getBiomeGenAt(0, 0);
        }
        initGalacticraftReflection();
        if (gcWorldChunkManagerSpace != null && gcChunkManagerGetBiome != null && gcWorldChunkManagerSpace.isInstance(manager)) {
            try {
                Object result = gcChunkManagerGetBiome.invoke(manager);
                if (result instanceof BiomeGenBase) {
                    return (BiomeGenBase) result;
                }
            } catch (Throwable ignored) {
                // Fall back to table lookup
            }
        }
        return null;
    }

    public static boolean isSpaceDimension(WorldServer world) {
        initGalacticraftReflection();
        return gcWorldProviderSpace != null && gcWorldProviderSpace.isInstance(world.provider);
    }

    @Nullable
    private static String galacticraftBodyName(WorldProvider provider) {
        initGalacticraftReflection();
        if (gcWorldProviderSpace == null || gcGetCelestialBody == null || gcBodyGetName == null
                || !gcWorldProviderSpace.isInstance(provider)) {
            return null;
        }
        try {
            Object body = gcGetCelestialBody.invoke(provider);
            if (body != null) {
                Object name = gcBodyGetName.invoke(body);
                return name instanceof String ? (String) name : null;
            }
        } catch (Throwable ignored) {
            // Fall back to getDimensionName()
        }
        return null;
    }

    private static void initGalacticraftReflection() {
        if (gcReflectionChecked) {
            return;
        }
        try {
            Class<?> providerCls = Class.forName("micdoodle8.mods.galacticraft.api.prefab.world.gen.WorldProviderSpace");
            Method getBody = providerCls.getMethod("getCelestialBody");
            Class<?> bodyCls = Class.forName("micdoodle8.mods.galacticraft.api.galaxies.CelestialBody");
            Method getName = bodyCls.getMethod("getName");
            gcWorldProviderSpace = providerCls;
            gcGetCelestialBody = getBody;
            gcBodyGetName = getName;
        } catch (Throwable ignored) {
            // Galacticraft not installed
        }
        try {
            Class<?> wcmCls = Class.forName("micdoodle8.mods.galacticraft.api.prefab.world.gen.WorldChunkManagerSpace");
            Method getBiome = wcmCls.getMethod("getBiome");
            gcWorldChunkManagerSpace = wcmCls;
            gcChunkManagerGetBiome = getBiome;
        } catch (Throwable ignored) {
            // Galacticraft not installed
        }
        gcReflectionChecked = true;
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

    static String normalizeDimensionName(@Nullable String name, int dimensionId) {
        if (name == null || name.trim().isEmpty()) {
            return "dim_" + dimensionId;
        }
        return normalizeDimensionName(name);
    }

    @Nullable
    public static String homeOf(BiomeGenBase biome, WorldServer world) {
        // Check vanilla biome IDs first so mods like Biomes O' Plenty replacing vanilla classes don't hijack them
        boolean vanilla = BiomeLocator.isVanillaBiomeId(biome.biomeID);
        String id = BiomeLocator.biomeId(biome);
        String owner = vanilla ? "minecraft" : ModOwnerLookup.ownerOf(biome.getClass());
        if (vanilla) {
            if (biome == BiomeGenBase.hell || biome.biomeID == 8) {
                id = "minecraft:hell";
            } else if (biome == BiomeGenBase.sky || biome.biomeID == 9) {
                id = "minecraft:sky";
            }
        }
        String className = biome.getClass().getName();
        String currentDim = dimensionOf(world);
        String worldType = world.getWorldInfo().getTerrainType().getWorldTypeName();
        return resolveHome(id, owner, className, currentDim, worldType);
    }

    @Nullable
    static String resolveHome(String rawId, String rawOwner, String className, String currentDim, @Nullable String worldType) {
        String id = rawId.toLowerCase(Locale.ROOT);
        String owner = rawOwner.toLowerCase(Locale.ROOT);
        String classLower = className.toLowerCase(Locale.ROOT);

        // 1. User / modpack JSON overrides always take precedence over the built-in table
        BiomeHomesOverrides custom = overrides;
        String home = custom.biomeDimensions.get(id);
        if (home != null) {
            return home;
        }
        home = custom.modDimensions.get(owner);
        if (home == null) {
            home = custom.modHomes.get(owner);
        }
        if (home != null) {
            return home;
        }
        if (custom.selfNamedDimensions.contains(owner)) {
            int colon = id.indexOf(':');
            return normalizeDimensionName(colon >= 0 ? id.substring(colon + 1) : id);
        }

        // 2. Built-in table
        home = BIOME_DIMENSIONS.get(id);
        if (home != null) {
            return home;
        }
        home = MOD_DIMENSIONS.get(owner);
        if (home == null) {
            home = MOD_HOMES.get(owner);
        }
        if (home != null) {
            return home;
        }
        if (SELF_NAMED_DIMENSIONS.contains(owner)) {
            int colon = id.indexOf(':');
            return colon >= 0 ? id.substring(colon + 1) : id;
        }
        if (SPACE_MODS.contains(owner)) {
            return resolveSpaceHome(id, owner, classLower, currentDim);
        }
        if ("biomesoplenty".equals(owner)) {
            if (classLower.contains(".biome.nether.")) {
                return NETHER;
            }
            if (classLower.contains(".biome.end.")) {
                return END;
            }
            return isBopOverworldActive(worldType) ? OVERWORLD : NOWHERE;
        }
        if ("minecraft".equals(owner)) {
            return OVERWORLD;
        }
        return null;
    }

    private static String resolveSpaceHome(String id, String owner, String classLower, String currentDim) {
        if (!OVERWORLD.equals(currentDim) && !NETHER.equals(currentDim) && !END.equals(currentDim)) {
            String compactDim = currentDim.replace("_", "").replace("-", "");
            if (compactDim.length() >= 2 && (classLower.contains(compactDim) || id.replace("_", "").contains(compactDim))) {
                return currentDim;
            }
        }
        return "space:" + owner;
    }

    static boolean isBopOverworldActive(@Nullable String worldType) {
        if (worldType != null) {
            String lower = worldType.trim().toLowerCase(Locale.ROOT);
            if (BOP_OVERWORLD_WORLD_TYPES.contains(lower) || lower.startsWith("rwg")) {
                return true;
            }
            if ("flat".equals(lower)) {
                return false;
            }
        }
        return hasBopInForgeBiomeManager();
    }

    private static boolean hasBopInForgeBiomeManager() {
        Boolean cached = bopInDefaultWorld;
        if (cached != null) {
            return cached;
        }
        boolean found = false;
        try {
            for (BiomeManager.BiomeType type : BiomeManager.BiomeType.values()) {
                List<BiomeManager.BiomeEntry> entries = BiomeManager.getBiomes(type);
                if (entries == null) {
                    continue;
                }
                for (BiomeManager.BiomeEntry entry : entries) {
                    if (entry != null && entry.biome != null
                            && entry.biome.getClass().getName().startsWith("biomesoplenty.")) {
                        found = true;
                        break;
                    }
                }
                if (found) {
                    break;
                }
            }
        } catch (Throwable ignored) {
            found = false;
        }
        bopInDefaultWorld = found;
        return found;
    }

    /**
     * Whether a biome may be in this dimension (same 3-tier logic as 1.12.2):
     * <ul>
     * <li>a mod dimension the table fully knows has only its own biomes</li>
     * <li>the overworld, the nether and the end have their own biomes and any the table doesn't know</li>
     * <li>any other dimension has whatever isn't known to belong to the nether, the end or a known mod dimension,
     * since many (Mystcraft, RFTools, Dream World...) reuse the overworld's biomes</li>
     * </ul>
     */
    public static boolean mayBeIn(BiomeGenBase biome, WorldServer world) {
        String dim = dimensionOf(world);
        String home = homeOf(biome, world);
        if (isSpaceDimension(world)) {
            if (NOWHERE.equals(home)) {
                return false;
            }
            if (FULLY_KNOWN.contains(dim) || overrides.fullyKnownDimensions.contains(dim)) {
                return dim.equals(home);
            }
            // Space planets (Galacticraft / GalaxySpace / ExtraPlanets / AmunRa) do not reuse Overworld/Nether/End biomes
            return home == null || dim.equals(home);
        }
        return mayBeInResolved(dim, home);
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

    public static boolean neverGenerates(BiomeGenBase biome) {
        return neverGeneratesId(BiomeLocator.biomeId(biome));
    }

    static boolean neverGeneratesId(String rawId) {
        String id = rawId.toLowerCase(Locale.ROOT);
        return NEVER_GENERATED.contains(id) || overrides.neverGenerated.contains(id);
    }

    public static boolean isUnlocatable(BiomeGenBase biome) {
        return isUnlocatableId(BiomeLocator.biomeId(biome));
    }

    static boolean isUnlocatableId(String rawId) {
        String id = rawId.toLowerCase(Locale.ROOT);
        return UNLOCATABLE.contains(id) || overrides.unlocatable.contains(id);
    }

}
