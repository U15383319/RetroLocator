package com.cosmos.retrobiomecompass.client;

import com.cosmos.retrobiomecompass.BiomeNames;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.StatCollector;

public final class ClientBiomeNames {

    private ClientBiomeNames() {
    }

    public static String displayName(String id) {
        String key = BiomeNames.key(id);
        return StatCollector.canTranslate(key) ? I18n.format(key) : BiomeNames.ownName(id);
    }

}
