package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrostructurecompass.StructureNames;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.StatCollector;

public final class ClientStructureNames {

    private ClientStructureNames() {
    }

    public static String displayName(String id) {
        String key = StructureNames.key(id);
        return StatCollector.canTranslate(key) ? I18n.format(key) : StructureNames.derivedName(id);
    }

}
