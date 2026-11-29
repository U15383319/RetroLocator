package com.cosmos.retrostructurecompass.item;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/**
 * Whether this compass skips structures the player has already visited or actively skipped. Defaults to true and
 * sits next to the target in the item's NBT, like {@link CompassSearchMode}.
 */
public final class CompassSkipVisited {

    private static final String TAG = "RetroStructureCompassSkipVisited";

    private CompassSkipVisited() {
    }

    public static boolean isEnabled(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null || !tag.hasKey(TAG) || tag.getBoolean(TAG);
    }

    public static void set(ItemStack stack, boolean enabled) {
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new NBTTagCompound());
        }
        stack.getTagCompound().setBoolean(TAG, enabled);
    }

}
