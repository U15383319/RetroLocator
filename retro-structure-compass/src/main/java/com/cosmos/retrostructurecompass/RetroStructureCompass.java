package com.cosmos.retrostructurecompass;

import com.cosmos.retrostructurecompass.network.MessageClearHistory;
import com.cosmos.retrostructurecompass.network.MessageLocate;
import com.cosmos.retrostructurecompass.network.MessageOpenCompass;
import com.cosmos.retrostructurecompass.network.MessageTeleport;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION, dependencies = "required-after:retrolocater@[1.2.0,)")
public class RetroStructureCompass {

    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_NAME);
    // Channel names are at most 20 characters, which the mod id is over; dedicated servers drop the connection otherwise
    public static final SimpleNetworkWrapper NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel("retrostructcompass");

    @SidedProxy(clientSide = "com.cosmos.retrostructurecompass.client.ClientProxy", serverSide = "com.cosmos.retrostructurecompass.CommonProxy")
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
