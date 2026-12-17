package com.cosmos.retrolocater.locate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BiomeHomesTest {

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

}
