package com.cosmos.retrostructurecompass;

import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import net.minecraft.item.Item;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class ModItems {

    public static final ItemStructureCompass STRUCTURE_COMPASS = new ItemStructureCompass();

    private ModItems() {
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(STRUCTURE_COMPASS);
    }

}
