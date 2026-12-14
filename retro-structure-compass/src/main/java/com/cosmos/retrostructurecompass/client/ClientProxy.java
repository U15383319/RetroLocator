package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrostructurecompass.CommonProxy;
import com.cosmos.retrostructurecompass.client.map.MapWaypoints;
import com.cosmos.retrostructurecompass.network.MessageOpenCompass;
import cpw.mods.fml.common.FMLCommonHandler;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit() {
        MinecraftForge.EVENT_BUS.register(new CompassHud());
        FMLCommonHandler.instance().bus().register(new MapWaypoints());
        MapWaypoints.addInstalledMaps();
    }

    @Override
    public void openCompassScreen(MessageOpenCompass message) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.currentScreen instanceof GuiStructureCompass) {
            ((GuiStructureCompass) minecraft.currentScreen).updateFromServer(message);
        } else {
            minecraft.displayGuiScreen(new GuiStructureCompass(message));
        }
    }

}
