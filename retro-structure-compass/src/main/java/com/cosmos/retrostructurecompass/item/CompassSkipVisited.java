package com.cosmos.retrostructurecompass.item;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import javax.annotation.Nullable;

public final class CompassSkipVisited {

    private static final String TAG = "RetroStructureCompassSkipVisited";

    private CompassSkipVisited() {
    }

    public static boolean isEnabled(@Nullable ItemStack stack) {
        if (stack == null) {
            return true;
        }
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
