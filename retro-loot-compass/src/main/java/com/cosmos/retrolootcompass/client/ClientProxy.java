package com.cosmos.retrolootcompass.client;

import com.cosmos.retrolootcompass.CommonProxy;
import com.cosmos.retrolootcompass.RetroLootCompassConfig;
import com.cosmos.retrolootcompass.Tags;
import com.cosmos.retrolootcompass.network.MessageTarget;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.MinecraftForge;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit() {
        MinecraftForge.EVENT_BUS.register(TargetHighlight.INSTANCE);
    }

    @Override
    public void setTarget(MessageTarget message) {
        ClientTarget.set(message);
    }

    @Override
    public void onCompassUsed(EntityPlayer player) {
        String where = ClientTarget.describe();
        if (where == null) {
            player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".target.none"));
            return;
        }
        if (RetroLootCompassConfig.highlightSeconds > 0) {
            TargetHighlight.start();
        }
        player.addChatComponentMessage(new ChatComponentText(where));
    }

}
