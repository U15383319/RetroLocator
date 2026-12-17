package com.cosmos.retrolocater.locate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BiomeHomesTest {

    @AfterEach
    void resetOverrides() {
        BiomeHomes.setOverridesForTest(BiomeHomesOverrides.EMPTY);
    }

    @Test
    void resolvesCaseInsensitiveDedicatedDimensions() {
        assertEquals("twilight_forest", BiomeHomes.resolveHome("TwilightForest:dark_forest", "TwilightForest", "twilightforest.biomes.TFBiomeDarkForest", "overworld", "default"));
        assertEquals("erebus", BiomeHomes.resolveHome("erebus:elysian_fields", "erebus", "erebus.world.biomes.BiomeElysianFields", "overworld", "default"));
        assertEquals("storage_cell", BiomeHomes.resolveHome("appliedenergistics2:storage_cell", "appliedenergistics2", "appeng.spatial.BiomeGenStorage", "overworld", "default"));
        assertEquals("mining_world", BiomeHomes.resolveHome("Aroma1997s Dimension:mining_biome", "Aroma1997s Dimension", "aroma1997.world.dimension.BiomeGenMining", "overworld", "default"));
        assertEquals("aether", BiomeHomes.resolveHome("aether:aether", "aether", "net.aetherteam.aether.worldgen.BiomeGenAether", "overworld", "default"));
        assertEquals("dungeons", BiomeHomes.resolveHome("aether:dungeons", "aether", "net.aetherteam.aether.dungeons.worldgen.DungeonsBiome", "overworld", "default"));
    }

    @Test
    void resolvesThaumcraftAndEtFuturumAndHeeDimensions() {
        assertEquals(BiomeHomes.OVERWORLD, BiomeHomes.resolveHome("Thaumcraft:magical_forest", "Thaumcraft", "thaumcraft.common.lib.world.biomes.BiomeGenMagicalForest", "overworld", "default"));
        assertEquals(BiomeHomes.OVERWORLD, BiomeHomes.resolveHome("Thaumcraft:tainted_land", "Thaumcraft", "thaumcraft.common.lib.world.biomes.BiomeGenTaint", "overworld", "default"));
        assertEquals("the_outer_lands", BiomeHomes.resolveHome("Thaumcraft:eldritch", "Thaumcraft", "thaumcraft.common.lib.world.biomes.BiomeGenEldritch", "overworld", "default"));
        assertEquals(BiomeHomes.NETHER, BiomeHomes.resolveHome("etfuturum:crimson_forest", "etfuturum", "ganymedes01.etfuturum.world.nether.biome.BiomeCrimsonForest", "overworld", "default"));
        assertEquals(BiomeHomes.END, BiomeHomes.resolveHome("HardcoreEnderExpansion:sky", "HardcoreEnderExpansion", "chylex.hee.world.biome.BiomeGenHardcoreEnd", "overworld", "default"));
    }

    @Test
    void resolvesBopNetherEndAndWorldTypes() {
        assertEquals(BiomeHomes.NETHER, BiomeHomes.resolveHome("BiomesOPlenty:polar_chasm", "BiomesOPlenty", "biomesoplenty.common.biome.nether.BiomeGenPolarChasm", "nether", "RWG"));
        assertEquals(BiomeHomes.END, BiomeHomes.resolveHome("BiomesOPlenty:spectral_garden", "BiomesOPlenty", "biomesoplenty.common.biome.end.BiomeGenSpectralGarden", "the_end", "RWG"));
        assertEquals(BiomeHomes.OVERWORLD, BiomeHomes.resolveHome("BiomesOPlenty:alps", "BiomesOPlenty", "biomesoplenty.common.biome.overworld.BiomeGenAlps", "overworld", "BIOMESOP"));
        assertEquals(BiomeHomes.OVERWORLD, BiomeHomes.resolveHome("BiomesOPlenty:alps", "BiomesOPlenty", "biomesoplenty.common.biome.overworld.BiomeGenAlps", "overworld", "RWG"));
        assertEquals(BiomeHomes.OVERWORLD, BiomeHomes.resolveHome("BiomesOPlenty:alps", "BiomesOPlenty", "biomesoplenty.common.biome.overworld.BiomeGenAlps", "overworld", "RWG2_CONTINENTS"));
        assertEquals("", BiomeHomes.resolveHome("BiomesOPlenty:alps", "BiomesOPlenty", "biomesoplenty.common.biome.overworld.BiomeGenAlps", "overworld", "flat"));
    }

    @Test
    void keepsSpaceModBiomesOutOfVanillaDimensionsAndMatchesPlanet() {
        String overworldHome = BiomeHomes.resolveHome("ExtraPlanets:kepler22b_plains", "ExtraPlanets",
                "com.mjr.extraplanets.planets.Kepler22b.worldgen.biome.BiomeGenKepler22bPlains", "overworld", "default");
        assertFalse(BiomeHomes.mayBeInResolved(BiomeHomes.OVERWORLD, overworldHome));
        assertFalse(BiomeHomes.mayBeInResolved(BiomeHomes.NETHER, overworldHome));
        assertFalse(BiomeHomes.mayBeInResolved(BiomeHomes.END, overworldHome));

        String keplerHome = BiomeHomes.resolveHome("ExtraPlanets:kepler22b_plains", "ExtraPlanets",
                "com.mjr.extraplanets.planets.Kepler22b.worldgen.biome.BiomeGenKepler22bPlains", "kepler_22b", "default");
        assertEquals("kepler_22b", keplerHome);
        assertTrue(BiomeHomes.mayBeInResolved("kepler_22b", keplerHome));
    }

    @Test
    void mayBeInFollowsThreeTierRules() {
        // Fully known mod dimension only lists its own biomes
        assertTrue(BiomeHomes.mayBeInResolved("twilight_forest", "twilight_forest"));
        assertFalse(BiomeHomes.mayBeInResolved("twilight_forest", BiomeHomes.OVERWORLD));
        assertFalse(BiomeHomes.mayBeInResolved("twilight_forest", null));

        // Vanilla dimensions allow their own + unknown, reject other dimensions
        assertTrue(BiomeHomes.mayBeInResolved(BiomeHomes.OVERWORLD, BiomeHomes.OVERWORLD));
        assertTrue(BiomeHomes.mayBeInResolved(BiomeHomes.OVERWORLD, null));
        assertFalse(BiomeHomes.mayBeInResolved(BiomeHomes.OVERWORLD, BiomeHomes.NETHER));
        assertFalse(BiomeHomes.mayBeInResolved(BiomeHomes.OVERWORLD, "twilight_forest"));

        // Unknown custom dimensions (e.g. Mystcraft / RFTools) reuse Overworld biomes
        assertTrue(BiomeHomes.mayBeInResolved("mystcraft_age", BiomeHomes.OVERWORLD));
        assertTrue(BiomeHomes.mayBeInResolved("mystcraft_age", null));
        assertFalse(BiomeHomes.mayBeInResolved("mystcraft_age", BiomeHomes.NETHER));
        assertFalse(BiomeHomes.mayBeInResolved("mystcraft_age", "twilight_forest"));
        assertNull(BiomeHomes.resolveHome("somemod:custom", "somemod", "com.example.BiomeCustom", "overworld", "default"));
    }

    @Test
    void jsonOverridesTakePrecedenceOverBuiltInTable() {
        String json = "{\n"
                + "  \"modDimensions\": { \"CustomDim\": \"Sky Realm\" },\n"
                + "  \"modHomes\": { \"ExtraMod\": \"Overworld\" },\n"
                + "  \"biomeDimensions\": {\n"
                + "    \"ExtraMod:nether_patch\": \"The Nether\",\n"
                + "    \"TwilightForest:dark_forest\": \"\",\n"
                + "    \"minecraft:mushroomisland\": \"End\"\n"
                + "  },\n"
                + "  \"neverGenerated\": [\"ExtraMod:unused\"],\n"
                + "  \"unlocatable\": [\"ExtraMod:cave\"]\n"
                + "}";
        BiomeHomes.setOverridesForTest(BiomeHomesOverrides.parse(new StringReader(json)));

        assertEquals("sky_realm", BiomeHomes.resolveHome("CustomDim:clouds", "CustomDim", "com.custom.BiomeClouds", "overworld", "default"));
        assertTrue(BiomeHomes.mayBeInResolved("sky_realm", "sky_realm"));
        assertFalse(BiomeHomes.mayBeInResolved("sky_realm", BiomeHomes.OVERWORLD));

        assertEquals(BiomeHomes.OVERWORLD, BiomeHomes.resolveHome("ExtraMod:valley", "ExtraMod", "com.extra.BiomeValley", "overworld", "default"));
        assertEquals(BiomeHomes.NETHER, BiomeHomes.resolveHome("ExtraMod:nether_patch", "ExtraMod", "com.extra.BiomeNether", "overworld", "default"));
        assertEquals("", BiomeHomes.resolveHome("TwilightForest:dark_forest", "TwilightForest", "twilightforest.biomes.TFBiomeDarkForest", "overworld", "default"));
        assertFalse(BiomeHomes.mayBeInResolved("twilight_forest", ""));
        assertEquals(BiomeHomes.END, BiomeHomes.resolveHome("minecraft:mushroomisland", "minecraft", "net.minecraft.world.biome.BiomeGenMushroomIsland", "overworld", "default"));
        assertTrue(BiomeHomes.neverGeneratesId("ExtraMod:unused"));
        assertTrue(BiomeHomes.isUnlocatableId("ExtraMod:cave"));
    }

}
