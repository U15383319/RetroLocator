package com.cosmos.retrobiomecompass;

import com.cosmos.retrobiomecompass.item.ItemBiomeCompass;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

public final class ModItems {

    public static ItemBiomeCompass BIOME_COMPASS;

    private ModItems() {
    }

    public static void register() {
        BIOME_COMPASS = new ItemBiomeCompass();
        GameRegistry.registerItem(BIOME_COMPASS, "biome_compass");
    }

    public static void registerRecipes() {
        GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(BIOME_COMPASS),
                "SLS",
                "LCL",
                "SLS",
                'S', "treeSapling",
                'L', "treeLeaves",
                'C', Items.compass));
    }

}
