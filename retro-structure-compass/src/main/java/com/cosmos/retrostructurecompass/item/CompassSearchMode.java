package com.cosmos.retrostructurecompass.item;

import com.cosmos.retrolocater.api.SearchMode;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import javax.annotation.Nullable;

public final class CompassSearchMode {

    private static final String TAG = "RetroStructureCompassSearch";
    private static final SearchMode[] MODES = SearchMode.values();

    private CompassSearchMode() {
    }

    public static SearchMode get(@Nullable ItemStack stack) {
        if (stack == null) {
            return SearchMode.DEFAULT;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(TAG)) {
            return SearchMode.DEFAULT;
        }
        return of(tag.getByte(TAG));
    }

    public static void set(ItemStack stack, SearchMode mode) {
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new NBTTagCompound());
        }
        stack.getTagCompound().setByte(TAG, (byte) mode.ordinal());
    }

    public static SearchMode of(int ordinal) {
        return ordinal >= 0 && ordinal < MODES.length ? MODES[ordinal] : SearchMode.DEFAULT;
    }

    public static SearchMode next(SearchMode mode) {
        return MODES[(mode.ordinal() + 1) % MODES.length];
    }

}
