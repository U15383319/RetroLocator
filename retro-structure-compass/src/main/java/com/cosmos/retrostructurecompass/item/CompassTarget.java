package com.cosmos.retrostructurecompass.item;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;

/**
 * What a compass is searching for, kept in the item's NBT so it travels with the item and syncs to the client.
 */
public final class CompassTarget {

    private static final String TAG = "RetroStructureCompass";

    private final String structure;
    private final int dimension;
    @Nullable
    private final BlockPos position;

    private CompassTarget(String structure, int dimension, @Nullable BlockPos position) {
        this.structure = structure;
        this.dimension = dimension;
        this.position = position;
    }

    @Nullable
    public static CompassTarget read(ItemStack stack) {
        NBTTagCompound root = stack.getTagCompound();
        if (root == null || !root.hasKey(TAG)) {
            return null;
        }
        NBTTagCompound tag = root.getCompoundTag(TAG);
        BlockPos position = tag.getBoolean("Found") ? new BlockPos(tag.getInteger("X"), 0, tag.getInteger("Z")) : null;
        return new CompassTarget(tag.getString("Structure"), tag.getInteger("Dimension"), position);
    }

    /**
     * @param position null when no such structure was found
     */
    public static void write(ItemStack stack, String structure, int dimension, @Nullable BlockPos position) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("Structure", structure);
        tag.setInteger("Dimension", dimension);
        tag.setBoolean("Found", position != null);
        if (position != null) {
            tag.setInteger("X", position.getX());
            tag.setInteger("Z", position.getZ());
        }
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new NBTTagCompound());
        }
        stack.getTagCompound().setTag(TAG, tag);
    }

    public String getStructure() {
        return structure;
    }

    public int getDimension() {
        return dimension;
    }

    /**
     * Only x and z are meaningful. Null when the last search found nothing.
     */
    @Nullable
    public BlockPos getPosition() {
        return position;
    }

}
