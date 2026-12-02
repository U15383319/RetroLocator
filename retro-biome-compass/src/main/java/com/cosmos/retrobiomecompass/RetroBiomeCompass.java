package com.cosmos.retrobiomecompass;

import com.cosmos.retrobiomecompass.network.MessageClearHistory;
import com.cosmos.retrobiomecompass.network.MessageLocate;
import com.cosmos.retrobiomecompass.network.MessageOpenCompass;
import com.cosmos.retrobiomecompass.network.MessageTeleport;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION, dependencies = "required-after:retrolocater@[1.2.0,)")
public class RetroBiomeCompass {

    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_NAME);
    // Channel names are at most 20 characters
    public static final SimpleNetworkWrapper NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel("retrobiomecompass");

    @SidedProxy(clientSide = "com.cosmos.retrobiomecompass.client.ClientProxy", serverSide = "com.cosmos.retrobiomecompass.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        NETWORK.registerMessage(MessageOpenCompass.Handler.class, MessageOpenCompass.class, 0, Side.CLIENT);
        NETWORK.registerMessage(MessageLocate.Handler.class, MessageLocate.class, 1, Side.SERVER);
        NETWORK.registerMessage(MessageTeleport.Handler.class, MessageTeleport.class, 2, Side.SERVER);
        NETWORK.registerMessage(MessageClearHistory.Handler.class, MessageClearHistory.class, 3, Side.SERVER);
        proxy.preInit();
    }

}
