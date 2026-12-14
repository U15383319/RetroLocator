package com.cosmos.retrostructurecompass;

import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

public final class ModItems {

    public static ItemStructureCompass STRUCTURE_COMPASS;

    private ModItems() {
    }

    public static void register() {
        STRUCTURE_COMPASS = new ItemStructureCompass();
        GameRegistry.registerItem(STRUCTURE_COMPASS, "structure_compass");
    }

    public static void registerRecipes() {
        GameRegistry.addShapedRecipe(new ItemStack(STRUCTURE_COMPASS),
                " M ",
                "MCM",
                " M ",
                'M', new ItemStack(Blocks.stonebrick, 1, 1),
                'C', Items.compass);
    }

}
