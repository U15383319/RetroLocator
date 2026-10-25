package com.cosmos.retrolocater.record;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.locate.StructureQuery;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;

import javax.annotation.Nullable;

public final class StructureRecorder {

    private StructureRecorder() {
    }

    public static void record(World world, String id, StructureBoundingBox box) {
        if (world.isRemote || id == null || id.isEmpty() || RetroLocaterConfig.isStructureDisabled(id)) {
            return;
        }
        // Ids are typed as one command argument
        StructureRecordData.get(world).add(id.trim().replace(' ', '_'), box);
    }

    public static void onTemplatePlaced(World world, @Nullable ResourceLocation templateId, Template template, BlockPos pos, PlacementSettings placement) {
        if (templateId == null || world.isRemote || !RetroLocaterConfig.templates.enabled) {
            return;
        }
        if (RetroLocaterConfig.templates.onlyDuringWorldGen && !WorldGenCapture.isPopulating()) {
            return;
        }
        if (!RetroLocaterConfig.templates.includeVanilla && "minecraft".equals(templateId.getNamespace())) {
            return;
        }
        BlockPos size = template.getSize();
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0) {
            return;
        }
        // Same transform Template#addBlocksToWorld applies to every block
        BlockPos first = Template.transformedBlockPos(placement, BlockPos.ORIGIN).add(pos);
        BlockPos last = Template.transformedBlockPos(placement, size.add(-1, -1, -1)).add(pos);
        record(world, StructureQuery.toId(templateId.getNamespace(), templateId.getPath()), new StructureBoundingBox(first, last));
    }

}
