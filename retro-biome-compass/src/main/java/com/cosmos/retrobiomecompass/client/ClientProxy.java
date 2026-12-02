package com.cosmos.retrobiomecompass.client;

import com.cosmos.retrobiomecompass.CommonProxy;
import com.cosmos.retrobiomecompass.ModItems;
import com.cosmos.retrobiomecompass.network.MessageOpenCompass;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit() {
        ModItems.BIOME_COMPASS.addPropertyOverride(new ResourceLocation("angle"), new CompassAngle());
        MinecraftForge.EVENT_BUS.register(new CompassHud());
    }

    @Override
    public void openCompassScreen(MessageOpenCompass message) {
        // Network thread: open or refresh the screen on the client thread
        Minecraft minecraft = Minecraft.getMinecraft();
        minecraft.addScheduledTask(() -> {
            if (minecraft.currentScreen instanceof GuiBiomeCompass) {
                ((GuiBiomeCompass) minecraft.currentScreen).updateFromServer(message);
            } else {
                minecraft.displayGuiScreen(new GuiBiomeCompass(message));
            }
        });
    }

}
