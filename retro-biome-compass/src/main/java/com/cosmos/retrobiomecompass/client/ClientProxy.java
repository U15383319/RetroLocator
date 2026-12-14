package com.cosmos.retrobiomecompass.client;

import com.cosmos.retrobiomecompass.CommonProxy;
import com.cosmos.retrobiomecompass.network.MessageOpenCompass;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit() {
        MinecraftForge.EVENT_BUS.register(new CompassHud());
    }

    @Override
    public void openCompassScreen(MessageOpenCompass message) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.currentScreen instanceof GuiBiomeCompass) {
            ((GuiBiomeCompass) minecraft.currentScreen).updateFromServer(message);
        } else {
            minecraft.displayGuiScreen(new GuiBiomeCompass(message));
        }
    }

}
