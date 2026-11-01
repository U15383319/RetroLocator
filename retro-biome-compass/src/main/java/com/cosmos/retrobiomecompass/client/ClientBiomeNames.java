package com.cosmos.retrobiomecompass.client;

import com.cosmos.retrobiomecompass.BiomeNames;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Biome names in the player's language, see {@link BiomeNames}
 */
@SideOnly(Side.CLIENT)
public final class ClientBiomeNames {

    private ClientBiomeNames() {
    }

    public static String displayName(String id) {
        String key = BiomeNames.key(id);
        return I18n.hasKey(key) ? I18n.format(key) : BiomeNames.ownName(id);
    }

}
