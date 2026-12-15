package com.cosmos.retrostructurecompass;

import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import com.cosmos.retrostructurecompass.network.MessageClearHistory;
import com.cosmos.retrostructurecompass.network.MessageLocate;
import com.cosmos.retrostructurecompass.network.MessageOpenCompass;
import com.cosmos.retrostructurecompass.network.MessageSetOptions;
import com.cosmos.retrostructurecompass.network.MessageTeleport;
import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION, dependencies = "required-after:retrolocater@[1.0.0,)",
        guiFactory = "com.cosmos.retrostructurecompass.client.RetroStructureCompassGuiFactory")
public class RetroStructureCompass {

    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_NAME);
    // Channel names are at most 20 characters
    public static final SimpleNetworkWrapper NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel("retrostructcompass");

    @SidedProxy(clientSide = "com.cosmos.retrostructurecompass.client.ClientProxy", serverSide = "com.cosmos.retrostructurecompass.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        RetroStructureCompassConfig.load(event.getSuggestedConfigurationFile());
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

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        ItemStructureCompass.clearAllSkippedPredictions();
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.player != null) {
            ItemStructureCompass.clearSkippedPredictions(event.player.getUniqueID());
        }
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (Tags.MOD_ID.equals(event.modID)) {
            RetroStructureCompassConfig.sync();
        }
    }

}
