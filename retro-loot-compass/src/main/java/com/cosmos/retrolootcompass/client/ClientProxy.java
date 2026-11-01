package com.cosmos.retrolootcompass.client;

import com.cosmos.retrolootcompass.CommonProxy;
import com.cosmos.retrolootcompass.ModItems;
import com.cosmos.retrolootcompass.RetroLootCompassConfig;
import com.cosmos.retrolootcompass.Tags;
import com.cosmos.retrolootcompass.network.MessageTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.MinecraftForge;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit() {
        ModItems.LOOT_COMPASS.addPropertyOverride(new ResourceLocation("angle"), new CompassAngle());
        MinecraftForge.EVENT_BUS.register(TargetHighlight.class);
    }

    @Override
    public void setTarget(MessageTarget message) {
        // Network thread: hand it to the client thread
        Minecraft.getMinecraft().addScheduledTask(() -> ClientTarget.set(message));
    }

    @Override
    public void onCompassUsed(EntityPlayer player) {
        String where = ClientTarget.describe();
        if (where == null) {
            player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".target.none"), true);
            return;
        }
        if (RetroLootCompassConfig.highlightSeconds > 0) {
            TargetHighlight.start();
        }
        player.sendStatusMessage(new TextComponentString(where), true);
    }

}
