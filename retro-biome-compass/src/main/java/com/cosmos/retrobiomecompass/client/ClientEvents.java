package com.cosmos.retrobiomecompass.client;

import com.cosmos.retrobiomecompass.ModItems;
import com.cosmos.retrobiomecompass.Tags;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = Tags.MOD_ID, value = Side.CLIENT)
public final class ClientEvents {

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        ModelLoader.setCustomModelResourceLocation(ModItems.BIOME_COMPASS, 0,
                new ModelResourceLocation(ModItems.BIOME_COMPASS.getRegistryName(), "inventory"));
    }

}
