package com.cosmos.retrolocater.locate;

import com.cosmos.retrolocater.util.ModOwnerLookup;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Which dimension a biome belongs to in 1.7.10 (vanilla and popular 1.7.10 mods).
 */
public final class BiomeHomes {

    public static final String OVERWORLD = "overworld";
    public static final String NETHER = "nether";
    public static final String END = "the_end";
    private static final String NOWHERE = "";
    private static final String BOP_WORLD_TYPE = "BIOMESOP";

    private static final Map<String, String> MOD_DIMENSIONS = new HashMap<>();
    private static final Map<String, String> MOD_HOMES = new HashMap<>();
    private static final Map<String, String> BIOME_DIMENSIONS = new HashMap<>();
    private static final Set<String> FULLY_KNOWN = new HashSet<>();
    private static final Set<String> NEVER_GENERATED = new HashSet<>();
    private static final Set<String> UNLOCATABLE = new HashSet<>();

    static {
        MOD_DIMENSIONS.put("TwilightForest", "twilight_forest");
        MOD_DIMENSIONS.put("thebetweenlands", "betweenlands");
        MOD_DIMENSIONS.put("aether_legacy", "aether");
        MOD_DIMENSIONS.put("erebus", "erebus");
        MOD_DIMENSIONS.put("atum", "atum");
        MOD_DIMENSIONS.put("tropicraft", "tropics");
        FULLY_KNOWN.addAll(MOD_DIMENSIONS.values());

        MOD_HOMES.put("Thaumcraft", OVERWORLD);
        MOD_HOMES.put("ExtrabiomesXL", OVERWORLD);
        MOD_HOMES.put("Highlands", OVERWORLD);
        MOD_HOMES.put("RTG", OVERWORLD);

        BIOME_DIMENSIONS.put("minecraft:hell", NETHER);
        BIOME_DIMENSIONS.put("minecraft:sky", END);

        for (String netherBop : Arrays.asList("corrupted_sands", "fungi_forest", "phantasmagoric_inferno", "undergarden", "visceral_heap", "boneyard")) {
            BIOME_DIMENSIONS.put("BiomesOPlenty:" + netherBop, NETHER);
        }
        // Thaumcraft 4 eerie/eldritch biomes are created by sinister nodes / obelisks rather than normal GenLayer terrain
        UNLOCATABLE.add("Thaumcraft:eldritch");
        UNLOCATABLE.add("Thaumcraft:eerie");
    }

    private BiomeHomes() {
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
        String name = world.provider.getDimensionName();
        return name == null ? "dim_" + world.provider.dimensionId : name.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    @Nullable
    public static String homeOf(BiomeGenBase biome, WorldServer world) {
        String id = BiomeLocator.biomeId(biome);
        String owner = ModOwnerLookup.ownerOf(biome.getClass());
        String home = BIOME_DIMENSIONS.get(id);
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
        if ("BiomesOPlenty".equalsIgnoreCase(owner)) {
            return BOP_WORLD_TYPE.equals(world.getWorldInfo().getTerrainType().getWorldTypeName()) ? OVERWORLD : NOWHERE;
        }
        if ("minecraft".equals(owner)) {
            if (biome == BiomeGenBase.hell) {
                return NETHER;
            }
            if (biome == BiomeGenBase.sky) {
                return END;
            }
            return OVERWORLD;
        }
        return null;
    }

    public static boolean mayBeIn(BiomeGenBase biome, WorldServer world) {
        String dim = dimensionOf(world);
        String home = homeOf(biome, world);
        if (NOWHERE.equals(home)) {
            return false;
        }
        if (home != null) {
            return dim.equals(home);
        }
        return !FULLY_KNOWN.contains(dim);
    }

    public static boolean neverGenerates(BiomeGenBase biome) {
        return NEVER_GENERATED.contains(BiomeLocator.biomeId(biome));
    }

    public static boolean isUnlocatable(BiomeGenBase biome) {
        return UNLOCATABLE.contains(BiomeLocator.biomeId(biome));
    }

}
