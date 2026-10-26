package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrostructurecompass.StructureNames;
import net.minecraft.client.resources.I18n;

/**
 * Structure names in the player's language, see {@link StructureNames}
 */
public final class ClientStructureNames {

    private ClientStructureNames() {
    }

    public static String displayName(String id) {
        String key = StructureNames.key(id);
        return I18n.hasKey(key) ? I18n.format(key) : StructureNames.derivedName(id);
    }

}
