package com.cosmos.retrolootcompass;

import com.cosmos.retrolootcompass.network.MessageTarget;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION, dependencies = "after:lootr")
public class RetroLootCompass {

    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_NAME);
    // Channel names are at most 20 characters
    public static final SimpleNetworkWrapper NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel("retrolootcompass");

    @SidedProxy(clientSide = "com.cosmos.retrolootcompass.client.ClientProxy", serverSide = "com.cosmos.retrolootcompass.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        NETWORK.registerMessage(MessageTarget.Handler.class, MessageTarget.class, 0, Side.CLIENT);
        proxy.preInit();
    }

}
