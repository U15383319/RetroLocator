package com.cosmos.retrobiomecompass;

import com.cosmos.retrobiomecompass.item.ItemBiomeCompass;
import net.minecraft.item.Item;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class ModItems {

    public static final ItemBiomeCompass BIOME_COMPASS = new ItemBiomeCompass();

    private ModItems() {
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(BIOME_COMPASS);
    }

}
