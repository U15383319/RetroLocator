package com.cosmos.retrobiomecompass;

import com.cosmos.retrobiomecompass.network.MessageClearHistory;
import com.cosmos.retrobiomecompass.network.MessageLocate;
import com.cosmos.retrobiomecompass.network.MessageOpenCompass;
import com.cosmos.retrobiomecompass.network.MessageSetOptions;
import com.cosmos.retrobiomecompass.network.MessageTeleport;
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
        guiFactory = "com.cosmos.retrobiomecompass.client.RetroBiomeCompassGuiFactory")
public class RetroBiomeCompass {

    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_NAME);
    public static final SimpleNetworkWrapper NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel("retrobiomecompass");

    @SidedProxy(clientSide = "com.cosmos.retrobiomecompass.client.ClientProxy", serverSide = "com.cosmos.retrobiomecompass.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        RetroBiomeCompassConfig.load(event.getSuggestedConfigurationFile());
        FMLCommonHandler.instance().bus().register(this);
        ModItems.register();
        NETWORK.registerMessage(MessageOpenCompass.Handler.class, MessageOpenCompass.class, 0, Side.CLIENT);
        NETWORK.registerMessage(MessageLocate.Handler.class, MessageLocate.class, 1, Side.SERVER);
        NETWORK.registerMessage(MessageTeleport.Handler.class, MessageTeleport.class, 2, Side.SERVER);
        NETWORK.registerMessage(MessageClearHistory.Handler.class, MessageClearHistory.class, 3, Side.SERVER);
        NETWORK.registerMessage(MessageSetOptions.Handler.class, MessageSetOptions.class, 4, Side.SERVER);
        proxy.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ModItems.registerRecipes();
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (Tags.MOD_ID.equals(event.modID)) {
            RetroBiomeCompassConfig.sync();
        }
    }

}
