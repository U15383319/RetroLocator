package com.cosmos.retrostructurecompass.history;

import com.cosmos.retrostructurecompass.RetroStructureCompassConfig;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StructureHistoryDataTest {

    @Test
    void recordsDeduplicatesPersistsAndClears() {
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        StructureHistoryData data = new StructureHistoryData(StructureHistoryData.NAME);

        // First record and nearby update (e.g. predicted anchor snapping to confirmed centre)
        assertTrue(data.record(alice, "minecraft:Village", new BlockPos(100, 64, 200), 32));
        assertFalse(data.record(alice, "minecraft:village", new BlockPos(118, 70, 185), 32));
        assertEquals(1, data.count(alice, "minecraft:Village"));

        // Distinct second structure
        assertTrue(data.record(alice, "minecraft:Village", new BlockPos(500, 64, 200), 32));
        assertTrue(data.record(alice, "minecraft:Stronghold", new BlockPos(-1200, 32, 900), 32));
        assertTrue(data.record(bob, "minecraft:Village", new BlockPos(100, 64, 200), 32));
        assertEquals(2, data.count(alice, "minecraft:Village"));
        assertEquals(3, data.totalCount(alice));

        // NBT round-trip
        NBTTagCompound saved = data.writeToNBT(new NBTTagCompound());
        StructureHistoryData loaded = new StructureHistoryData(StructureHistoryData.NAME);
        loaded.readFromNBT(saved);

        assertEquals(2, loaded.count(alice, "minecraft:Village"));
        assertEquals(1, loaded.count(alice, "minecraft:Stronghold"));
        assertEquals(1, loaded.count(bob, "minecraft:Village"));

        Predicate<BlockPos> excluded = loaded.exclusionPredicate(alice, "minecraft:Village", 32);
        assertNotNull(excluded);
        // Matches updated first coordinates, regardless of Y
        assertTrue(excluded.test(new BlockPos(118, 0, 185)));
        assertTrue(excluded.test(new BlockPos(140, 90, 205)));
        // Matches second coordinates
        assertTrue(excluded.test(new BlockPos(500, 64, 200)));
        // Does not match third distant structure
        assertFalse(excluded.test(new BlockPos(900, 64, 200)));

        // Clearing one structure only removes that structure for that player
        assertEquals(2, loaded.clear(alice, "minecraft:Village"));
        assertEquals(0, loaded.count(alice, "minecraft:Village"));
        assertNull(loaded.exclusionPredicate(alice, "minecraft:Village", 32));
        assertEquals(1, loaded.count(alice, "minecraft:Stronghold"));
        assertEquals(1, loaded.count(bob, "minecraft:Village"));

        // Clearing all for Alice leaves Bob intact
        assertEquals(1, loaded.clearAll(alice));
        assertEquals(0, loaded.totalCount(alice));
        assertEquals(1, loaded.totalCount(bob));
    }

    @Test
    void enforcesMaxEntriesPerStructureCap() {
        int previousCap = RetroStructureCompassConfig.history.maxEntriesPerStructure;
        try {
            RetroStructureCompassConfig.history.maxEntriesPerStructure = 2;
            UUID player = UUID.randomUUID();
            StructureHistoryData data = new StructureHistoryData(StructureHistoryData.NAME);
            data.record(player, "minecraft:Village", new BlockPos(0, 0, 0), 32);
            data.record(player, "minecraft:Village", new BlockPos(500, 0, 0), 32);
            data.record(player, "minecraft:Village", new BlockPos(1000, 0, 0), 32);

            assertEquals(2, data.count(player, "minecraft:Village"));
            Predicate<BlockPos> excluded = data.exclusionPredicate(player, "minecraft:Village", 32);
            assertNotNull(excluded);
            // Oldest (0, 0) dropped; newer two retained
            assertFalse(excluded.test(new BlockPos(0, 0, 0)));
            assertTrue(excluded.test(new BlockPos(500, 0, 0)));
            assertTrue(excluded.test(new BlockPos(1000, 0, 0)));
        } finally {
            RetroStructureCompassConfig.history.maxEntriesPerStructure = previousCap;
        }
    }

}
