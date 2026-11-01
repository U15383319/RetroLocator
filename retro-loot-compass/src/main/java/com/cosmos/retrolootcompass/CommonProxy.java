package com.cosmos.retrolootcompass;

import com.cosmos.retrolootcompass.network.MessageTarget;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Dedicated server side: nothing to show.
 */
public class CommonProxy {

    public void preInit() {
    }

    public void setTarget(MessageTarget message) {
    }

    /**
     * The compass was right-clicked on the client
     */
    public void onCompassUsed(EntityPlayer player) {
    }

}
