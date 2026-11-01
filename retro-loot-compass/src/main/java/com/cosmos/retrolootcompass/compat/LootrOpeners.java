package com.cosmos.retrolootcompass.compat;

import noobanidus.mods.lootr.api.entity.ILootCart;
import noobanidus.mods.lootr.api.tile.ILootTile;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Lootr's API (chests, trapped chests, shulker boxes and inventories are ILootTiles, chest minecarts ILootCarts).
 * Only touched through {@link LootrCompat}.
 */
final class LootrOpeners {

    private LootrOpeners() {
    }

    @Nullable
    static Boolean isUnopenedBy(Object container, UUID player) {
        if (container instanceof ILootTile) {
            return !((ILootTile) container).getOpeners().contains(player);
        }
        if (container instanceof ILootCart) {
            return !((ILootCart) container).getOpeners().contains(player);
        }
        return null;
    }

}
