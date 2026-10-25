package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrostructurecompass.ModItems;
import com.cosmos.retrostructurecompass.Tags;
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
        ModelLoader.setCustomModelResourceLocation(ModItems.STRUCTURE_COMPASS, 0,
                new ModelResourceLocation(ModItems.STRUCTURE_COMPASS.getRegistryName(), "inventory"));
    }

}
