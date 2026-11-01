package com.cosmos.retrolootcompass.compat;

import net.minecraftforge.fml.common.Loader;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Lootr gives every player their own loot from the same container. Its containers keep the vanilla loot table for
 * good (so each player's copy can be filled from it), so whether one is still unopened depends on who asks: Lootr
 * remembers the players who opened it.
 */
public final class LootrCompat {

    private static final boolean LOADED = Loader.isModLoaded("lootr");

    private LootrCompat() {
    }

    /**
     * @return null if the container (a tile entity or an entity) isn't Lootr's, otherwise whether this player hasn't
     * opened it yet
     */
    @Nullable
    public static Boolean isUnopenedBy(Object container, UUID player) {
        // LootrOpeners refers to Lootr's classes, so it is only loaded with Lootr installed
        return LOADED ? LootrOpeners.isUnopenedBy(container, player) : null;
    }

}
