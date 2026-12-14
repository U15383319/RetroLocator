package com.cosmos.retrobiomecompass.history;

import com.cosmos.retrolocater.api.BlockPos;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BiomeHistoryDataTest {

    @Test
    void recordsDeduplicatesPersistsAndClears() {
        BiomeHistoryData data = new BiomeHistoryData(BiomeHistoryData.NAME);
        UUID player = UUID.randomUUID();

        assertTrue(data.record(player, "minecraft:desert", new BlockPos(400, 64, -200), 64));
        assertFalse(data.record(player, "minecraft:DESERT", new BlockPos(420, 64, -180), 64));
        assertTrue(data.record(player, "minecraft:desert", new BlockPos(1200, 64, 900), 64));
        assertEquals(2, data.count(player, "minecraft:desert"));

        List<BlockPos> positions = data.positions(player, "minecraft:desert");
        assertEquals(2, positions.size());
        assertEquals(420, positions.get(0).getX());
        assertEquals(1200, positions.get(1).getX());

        NBTTagCompound nbt = new NBTTagCompound();
        data.writeToNBT(nbt);

        BiomeHistoryData reloaded = new BiomeHistoryData(BiomeHistoryData.NAME);
        reloaded.readFromNBT(nbt);
        assertEquals(2, reloaded.count(player, "minecraft:desert"));
        assertEquals(2, reloaded.totalCount(player));

        assertEquals(2, reloaded.clearAll(player));
        assertEquals(0, reloaded.totalCount(player));
    }

}
