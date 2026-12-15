package com.cosmos.retrolootcompass;

import com.cosmos.retrolootcompass.network.MessageTarget;
import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION, dependencies = "required-after:retrolocater@[1.0.0,)",
        guiFactory = "com.cosmos.retrolootcompass.client.RetroLootCompassGuiFactory")
public class RetroLootCompass {

    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_NAME);
    public static final SimpleNetworkWrapper NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel("retrolootcompass");

    @SidedProxy(clientSide = "com.cosmos.retrolootcompass.client.ClientProxy", serverSide = "com.cosmos.retrolootcompass.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        RetroLootCompassConfig.load(event.getSuggestedConfigurationFile());
        FMLCommonHandler.instance().bus().register(this);
        FMLCommonHandler.instance().bus().register(LootSearch.INSTANCE);
        ModItems.register();
        NETWORK.registerMessage(MessageTarget.Handler.class, MessageTarget.class, 0, Side.CLIENT);
        proxy.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ModItems.registerRecipes();
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (Tags.MOD_ID.equals(event.modID)) {
            RetroLootCompassConfig.sync();
        }
    }

}
