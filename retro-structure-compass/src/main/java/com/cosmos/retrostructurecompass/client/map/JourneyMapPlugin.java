package com.cosmos.retrostructurecompass.client.map;

import com.cosmos.retrostructurecompass.Tags;
import journeymap.client.api.ClientPlugin;
import journeymap.client.api.IClientAPI;
import journeymap.client.api.IClientPlugin;
import journeymap.client.api.event.ClientEvent;

/**
 * Found and loaded by JourneyMap 5.x (its plugin API 1.4) when it is installed; nothing else refers to this class,
 * so without JourneyMap it is never loaded.
 */
@ClientPlugin
public class JourneyMapPlugin implements IClientPlugin {

    @Override
    public void initialize(IClientAPI api) {
        MapWaypoints.addMap(new JourneyMapWaypoints(api));
    }

    @Override
    public String getModId() {
        return Tags.MOD_ID;
    }

    @Override
    public void onEvent(ClientEvent event) {
    }

}
