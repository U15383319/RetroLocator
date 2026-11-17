package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrostructurecompass.CommonProxy;
import com.cosmos.retrostructurecompass.ModItems;
import com.cosmos.retrostructurecompass.client.map.MapWaypoints;
import com.cosmos.retrostructurecompass.network.MessageOpenCompass;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit() {
        ModItems.STRUCTURE_COMPASS.addPropertyOverride(new ResourceLocation("angle"), new CompassAngle());
        MinecraftForge.EVENT_BUS.register(new CompassHud());
        MinecraftForge.EVENT_BUS.register(new MapWaypoints());
        MapWaypoints.addInstalledMaps();
    }

    @Override
    public void openCompassScreen(MessageOpenCompass message) {
        // Network thread: open the screen on the client thread
        Minecraft minecraft = Minecraft.getMinecraft();
        minecraft.addScheduledTask(() -> minecraft.displayGuiScreen(new GuiStructureCompass(message)));
    }

}
