package com.cosmos.retrolocater.poi;

import com.cosmos.retrolocater.RetroLocater;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.loot.ILootContainer;
import net.minecraftforge.fml.common.Loader;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Lootr gives every player their own loot from the same container, so its containers keep their loot table for good
 * and "unopened" depends on who asks: Lootr remembers the players who opened each one. Its API (chests, trapped
 * chests, shulker boxes and inventories are ILootTiles, chest minecarts ILootCarts) is looked up by name: compiling
 * against Lootr breaks the reobfuscation of this mod's own calls into Minecraft.
 */
final class LootrCompat {

    @Nullable
    private static final Class<?> LOOT_TILE = lootrClass("noobanidus.mods.lootr.api.tile.ILootTile");
    @Nullable
    private static final Class<?> LOOT_CART = lootrClass("noobanidus.mods.lootr.api.entity.ILootCart");
    @Nullable
    private static final Method TILE_OPENERS = method(LOOT_TILE, "getOpeners");
    @Nullable
    private static final Method TILE_TABLE = method(LOOT_TILE, "getTable");
    @Nullable
    private static final Method CART_OPENERS = method(LOOT_CART, "getOpeners");

    private LootrCompat() {
    }

    @Nullable
    private static Class<?> lootrClass(String name) {
        if (!Loader.isModLoaded("lootr")) {
            return null;
        }
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            RetroLocater.LOGGER.warn("Lootr is installed but has no {}; its containers count as opened once anyone opens them", name);
            return null;
        }
    }

    @Nullable
    private static Method method(@Nullable Class<?> owner, String name) {
        try {
            return owner == null ? null : owner.getMethod(name);
        } catch (NoSuchMethodException e) {
            RetroLocater.LOGGER.warn("Lootr's {} has no {}()", owner.getName(), name);
            return null;
        }
    }

    /**
     * The players who opened a Lootr container (tile entity or chest minecart), null if it isn't Lootr's
     */
    @Nullable
    @SuppressWarnings("unchecked")
    static Set<UUID> openersOf(Object container) {
        Method openers = LOOT_TILE != null && LOOT_TILE.isInstance(container) ? TILE_OPENERS
                : LOOT_CART != null && LOOT_CART.isInstance(container) ? CART_OPENERS : null;
        if (openers == null) {
            return null;
        }
        try {
            return new HashSet<>((Set<UUID>) openers.invoke(container));
        } catch (ReflectiveOperationException | ClassCastException e) {
            RetroLocater.LOGGER.debug("Could not read who opened {}", container, e);
            return null;
        }
    }

    /**
     * A Lootr container's loot table, null if it has none (chests Lootr converted from ones filled without a loot
     * table) or isn't Lootr's
     */
    @Nullable
    static String tableOf(Object container) {
        Object table = null;
        try {
            if (TILE_TABLE != null && LOOT_TILE.isInstance(container)) {
                table = TILE_TABLE.invoke(container);
            } else if (container instanceof ILootContainer) {
                table = ((ILootContainer) container).getLootTable();
            }
        } catch (ReflectiveOperationException e) {
            RetroLocater.LOGGER.debug("Could not read the loot table of {}", container, e);
        }
        return table instanceof ResourceLocation ? table.toString() : null;
    }

    /**
     * Unopened for this player, or with no player (the console), unopened by anyone
     */
    static boolean isUnopened(Set<UUID> openers, @Nullable UUID player) {
        return player != null ? !openers.contains(player) : openers.isEmpty();
    }

}
