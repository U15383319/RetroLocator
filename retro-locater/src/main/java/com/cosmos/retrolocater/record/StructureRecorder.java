package com.cosmos.retrolocater.record;

import com.cosmos.retrolocater.RetroLocaterConfig;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;

public final class StructureRecorder {

    private StructureRecorder() {
    }

    public static void record(World world, String id, StructureBoundingBox box) {
        if (world == null || world.isRemote || id == null || id.isEmpty() || RetroLocaterConfig.isStructureDisabled(id)) {
            return;
        }
        StructureRecordData.get(world).add(id.trim().replace(' ', '_'), box);
    }

}
