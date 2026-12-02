package com.cosmos.retrobiomecompass.history;

import com.cosmos.retrobiomecompass.RetroBiomeCompassConfig;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BiomeHistoryDataTest {

    @Test
    void recordsDeduplicatesPersistsAndClears() {
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        BiomeHistoryData data = new BiomeHistoryData(BiomeHistoryData.NAME);

        // First record and nearby update within dedupe radius
        assertTrue(data.record(alice, "minecraft:Desert", new BlockPos(200, 64, 100), 64));
        assertFalse(data.record(alice, "minecraft:desert", new BlockPos(220, 70, 110), 64));
        assertEquals(1, data.count(alice, "minecraft:desert"));

        // Distinct second desert patch and another biome
        assertTrue(data.record(alice, "minecraft:desert", new BlockPos(1400, 64, 100), 64));
        assertTrue(data.record(alice, "minecraft:jungle", new BlockPos(-800, 64, -500), 64));
        assertTrue(data.record(bob, "minecraft:desert", new BlockPos(200, 64, 100), 64));
        assertEquals(2, data.count(alice, "minecraft:desert"));
        assertEquals(3, data.totalCount(alice));

        // NBT round-trip
        NBTTagCompound saved = data.writeToNBT(new NBTTagCompound());
        BiomeHistoryData loaded = new BiomeHistoryData(BiomeHistoryData.NAME);
        loaded.readFromNBT(saved);

        assertEquals(2, loaded.count(alice, "minecraft:desert"));
        assertEquals(1, loaded.count(alice, "minecraft:jungle"));
        assertEquals(1, loaded.count(bob, "minecraft:desert"));

        List<BlockPos> deserts = loaded.positions(alice, "minecraft:desert");
        assertEquals(2, deserts.size());
        assertEquals(220, deserts.get(0).getX());
        assertEquals(110, deserts.get(0).getZ());
        assertEquals(1400, deserts.get(1).getX());
        assertEquals(100, deserts.get(1).getZ());

        // Clearing one biome only removes that biome for that player
        assertEquals(2, loaded.clear(alice, "minecraft:desert"));
        assertEquals(0, loaded.count(alice, "minecraft:desert"));
        assertTrue(loaded.positions(alice, "minecraft:desert").isEmpty());
        assertEquals(1, loaded.count(alice, "minecraft:jungle"));
        assertEquals(1, loaded.count(bob, "minecraft:desert"));

        // Clearing all only affects that player
        assertEquals(1, loaded.clearAll(alice));
        assertEquals(0, loaded.totalCount(alice));
        assertEquals(1, loaded.count(bob, "minecraft:desert"));
    }

    @Test
    void enforcesMaxEntriesPerBiomeCap() {
        int previousCap = RetroBiomeCompassConfig.history.maxEntriesPerBiome;
        try {
            RetroBiomeCompassConfig.history.maxEntriesPerBiome = 3;
            UUID player = UUID.randomUUID();
            BiomeHistoryData data = new BiomeHistoryData(BiomeHistoryData.NAME);

            for (int i = 0; i < 5; i++) {
                data.record(player, "minecraft:plains", new BlockPos(i * 1000, 64, 0), 64);
            }
            assertEquals(3, data.count(player, "minecraft:plains"));
            List<BlockPos> remaining = data.positions(player, "minecraft:plains");
            assertEquals(2000, remaining.get(0).getX());
            assertEquals(3000, remaining.get(1).getX());
            assertEquals(4000, remaining.get(2).getX());
        } finally {
            RetroBiomeCompassConfig.history.maxEntriesPerBiome = previousCap;
        }
    }

}
