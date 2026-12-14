package com.cosmos.retrolootcompass;

import com.cosmos.retrolootcompass.item.ItemLootCompass;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

public final class ModItems {

    public static ItemLootCompass LOOT_COMPASS;

    private ModItems() {
    }

    public static void register() {
        LOOT_COMPASS = new ItemLootCompass();
        GameRegistry.registerItem(LOOT_COMPASS, "loot_compass");
    }

    public static void registerRecipes() {
        if (!RetroLootCompassConfig.enableRecipe) {
            return;
        }
        GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(LOOT_COMPASS),
                "GEG",
                "GCG",
                "GDG",
                'G', "ingotGold",
                'E', new ItemStack(Blocks.ender_chest),
                'C', new ItemStack(Items.compass),
                'D', "gemDiamond"));
    }

}
