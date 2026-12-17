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
    void builtInTableNormalizesDimensions() {
        assertEquals("twilight_forest", BiomeHomes.resolveHome("twilightforest", "dark_forest", "default", false));
        assertEquals("aetheri", BiomeHomes.resolveHome("aether_legacy", "aether_highlands", "default", false));
        assertEquals("the_dreadlands", BiomeHomes.resolveHome("abyssalcraft", "dreadlands", "default", false));
        assertEquals(BiomeHomes.OVERWORLD, BiomeHomes.resolveHome("suikecherry", "suike_cherry_grove", "default", false));
        assertEquals(BiomeHomes.NETHER, BiomeHomes.resolveHome("nb", "crimson_forest", "default", false));
        assertNull(BiomeHomes.resolveHome("unknownmod", "mystery", "default", false));
    }

    @Test
    void jsonOverridesAddOverrideAndHideEntries() {
        String json = "{\n"
                + "  \"_comment\": \"ignored\",\n"
                + "  \"modDimensions\": { \"CustomDimMod\": \"Crystal Cavern\" },\n"
                + "  \"modHomes\": { \"ExtraBiomes\": \"Overworld\" },\n"
                + "  \"biomeDimensions\": {\n"
                + "    \"ExtraBiomes:hell_pocket\": \"The Nether\",\n"
                + "    \"minecraft:mushroom_island\": \"\",\n"
                + "    \"twilightforest:dark_forest\": \"Overworld\"\n"
                + "  },\n"
                + "  \"selfNamedDimensions\": [\"PortalMod\"],\n"
                + "  \"neverGenerated\": [\"ExtraBiomes:unused\"],\n"
                + "  \"unlocatable\": [\"ExtraBiomes:deep_cave\"]\n"
                + "}";
        BiomeHomes.setOverridesForTest(BiomeHomesOverrides.parse(new StringReader(json)));

        assertEquals("crystal_cavern", BiomeHomes.resolveHome("customdimmod", "shard_plains", "default", false));
        assertTrue(BiomeHomes.mayBeInResolved("crystal_cavern", "crystal_cavern"));
        assertFalse(BiomeHomes.mayBeInResolved("crystal_cavern", BiomeHomes.OVERWORLD));

        assertEquals(BiomeHomes.OVERWORLD, BiomeHomes.resolveHome("extrabiomes", "meadow", "default", false));
        assertEquals(BiomeHomes.NETHER, BiomeHomes.resolveHome("extrabiomes", "hell_pocket", "default", false));
        assertEquals("", BiomeHomes.resolveHome("minecraft", "mushroom_island", "default", false));
        assertFalse(BiomeHomes.mayBeInResolved(BiomeHomes.OVERWORLD, ""));
        // Built-in biome overridden by JSON
        assertEquals(BiomeHomes.OVERWORLD, BiomeHomes.resolveHome("twilightforest", "dark_forest", "default", false));
        assertEquals("shadow_realm", BiomeHomes.resolveHome("portalmod", "shadow_realm", "default", false));
        assertTrue(BiomeHomes.neverGeneratesId("extrabiomes:unused"));
        assertTrue(BiomeHomes.isUnlocatableId("extrabiomes:deep_cave"));
    }

}
