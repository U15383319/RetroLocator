package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.google.common.collect.ImmutableMap;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.MapGenStructureData;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.common.Loader;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Electroblob's Wizardry keeps every structure it placed in the world's data, one MapGenStructureData per kind with
 * each structure's bounding box (WorldGenWizardryStructure#generate). Reading it finds the ones generated before
 * Retro Locator Almanac was installed too. They go under the same ids as the structures predicted and recorded as they
 * generate: the generator's, e.g. ebwizardry:WorldGenWizardTower.
 */
public final class WizardryCompat extends ModRecordSource {

    private static final String MOD_ID = "ebwizardry";
    /**
     * Wizardry's structure names (WorldGenWizardryStructure#getStructureName) to ids
     */
    private static final Map<String, String> IDS = ImmutableMap.of(
            "wizard_tower", MOD_ID + ":WorldGenWizardTower",
            "obelisk", MOD_ID + ":WorldGenObelisk",
            "shrine", MOD_ID + ":WorldGenShrine",
            "library_ruins", MOD_ID + ":WorldGenLibraryRuins",
            "underground_library_ruins", MOD_ID + ":WorldGenUndergroundLibraryRuins");

    private WizardryCompat() {
        super("Electroblob's Wizardry");
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.wizardry || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        RetroLocaterAPI.registerSource(new WizardryCompat());
        // Each kind places one of several templates; the kinds are what players look for
        for (String name : IDS.keySet()) {
            RetroLocaterConfig.disableForCompat(MOD_ID + ":" + name + "_*");
        }
    }

    @Override
    protected Map<String, List<BlockPos>> read(WorldServer world) {
        Map<String, List<BlockPos>> found = new HashMap<>();
        for (Map.Entry<String, String> kind : IDS.entrySet()) {
            MapGenStructureData data = (MapGenStructureData) world.getPerWorldStorage().getOrLoadData(MapGenStructureData.class, kind.getKey());
            if (data == null) {
                continue;
            }
            NBTTagCompound entries = data.getTagCompound();
            List<BlockPos> positions = new ArrayList<>();
            for (String key : entries.getKeySet()) {
                NBTBase entry = entries.getTag(key);
                if (entry instanceof NBTTagCompound && ((NBTTagCompound) entry).hasKey("BB", Constants.NBT.TAG_INT_ARRAY)) {
                    StructureBoundingBox box = new StructureBoundingBox(((NBTTagCompound) entry).getIntArray("BB"));
                    positions.add(new BlockPos((box.minX + box.maxX) >> 1, box.minY, (box.minZ + box.maxZ) >> 1));
                }
            }
            found.put(kind.getValue(), positions);
        }
        return found;
    }

}
