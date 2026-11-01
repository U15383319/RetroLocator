package com.cosmos.retrolootcompass;

import com.cosmos.retrolootcompass.item.ItemLootCompass;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.oredict.ShapedOreRecipe;

@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class ModItems {

    public static final ItemLootCompass LOOT_COMPASS = new ItemLootCompass();

    private ModItems() {
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(LOOT_COMPASS);
    }

    /**
     * Registered here rather than as a JSON recipe so the config can leave it out. Laid out like Looter's Compass
     * (1.20), with a diamond where it has an echo shard, which 1.12 doesn't have.
     */
    @SubscribeEvent
    public static void registerRecipes(RegistryEvent.Register<IRecipe> event) {
        if (!RetroLootCompassConfig.enableRecipe) {
            return;
        }
        ResourceLocation name = new ResourceLocation(Tags.MOD_ID, "loot_compass");
        event.getRegistry().register(new ShapedOreRecipe(name, new ItemStack(LOOT_COMPASS),
                "GEG",
                "GCG",
                "GDG",
                'G', "ingotGold",
                'E', new ItemStack(Blocks.ENDER_CHEST),
                'C', new ItemStack(Items.COMPASS),
                'D', "gemDiamond").setRegistryName(name));
    }

}
