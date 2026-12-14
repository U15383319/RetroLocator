package com.cosmos.retrostructurecompass.history;

import com.cosmos.retrolocater.api.BlockPos;
import net.minecraft.nbt.NBTTagCompound;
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
        StructureHistoryData data = new StructureHistoryData(StructureHistoryData.NAME);
        UUID player = UUID.randomUUID();

        assertTrue(data.record(player, "minecraft:Village", new BlockPos(100, 64, 200), 32));
        // Nearby update deduplicates instead of duplicating
        assertFalse(data.record(player, "minecraft:village", new BlockPos(110, 64, 195), 32));
        assertTrue(data.record(player, "minecraft:Village", new BlockPos(500, 64, -300), 32));
        assertEquals(2, data.count(player, "minecraft:Village"));

        Predicate<BlockPos> excluded = data.exclusionPredicate(player, "minecraft:Village", 32);
        assertNotNull(excluded);
        assertTrue(excluded.test(new BlockPos(120, 64, 200)));
        assertTrue(excluded.test(new BlockPos(515, 64, -290)));
        assertFalse(excluded.test(new BlockPos(300, 64, 300)));

        NBTTagCompound nbt = new NBTTagCompound();
        data.writeToNBT(nbt);

        StructureHistoryData reloaded = new StructureHistoryData(StructureHistoryData.NAME);
        reloaded.readFromNBT(nbt);
        assertEquals(2, reloaded.count(player, "minecraft:Village"));
        assertEquals(2, reloaded.totalCount(player));

        assertEquals(2, reloaded.clear(player, "minecraft:Village"));
        assertNull(reloaded.exclusionPredicate(player, "minecraft:Village", 32));
        assertEquals(0, reloaded.totalCount(player));
    }

}
