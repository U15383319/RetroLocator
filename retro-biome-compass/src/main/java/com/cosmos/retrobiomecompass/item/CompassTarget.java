package com.cosmos.retrobiomecompass.item;

import com.cosmos.retrolocater.api.BlockPos;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import javax.annotation.Nullable;

public final class CompassTarget {

    private static final String TAG = "RetroBiomeCompass";

    private final String biome;
    private final int dimension;
    @Nullable
    private final BlockPos position;
    private final boolean visited;
    private final int skipped;

    private CompassTarget(String biome, int dimension, @Nullable BlockPos position, boolean visited, int skipped) {
        this.biome = biome;
        this.dimension = dimension;
        this.position = position;
        this.visited = visited;
        this.skipped = skipped;
    }

    @Nullable
    public static CompassTarget read(@Nullable ItemStack stack) {
        if (stack == null) {
            return null;
        }
        NBTTagCompound root = stack.getTagCompound();
        if (root == null || !root.hasKey(TAG)) {
            return null;
        }
        NBTTagCompound tag = root.getCompoundTag(TAG);
        BlockPos position = tag.getBoolean("Found") ? new BlockPos(tag.getInteger("X"), 0, tag.getInteger("Z")) : null;
        return new CompassTarget(tag.getString("Biome"), tag.getInteger("Dimension"), position,
                position != null && tag.getBoolean("Visited"),
                position == null ? tag.getInteger("Skipped") : 0);
    }

    public static void write(ItemStack stack, String biome, int dimension, @Nullable BlockPos position) {
        write(stack, biome, dimension, position, false, 0);
    }

    public static void writeExhausted(ItemStack stack, String biome, int dimension, int skipped) {
        write(stack, biome, dimension, null, false, skipped);
    }

    public static void markVisited(ItemStack stack) {
        CompassTarget current = read(stack);
        if (current != null && current.position != null) {
            write(stack, current.biome, current.dimension, current.position, true, 0);
        }
    }

    private static void write(ItemStack stack, String biome, int dimension, @Nullable BlockPos position, boolean visited, int skipped) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("Biome", biome);
        tag.setInteger("Dimension", dimension);
        tag.setBoolean("Found", position != null);
        if (position != null) {
            tag.setInteger("X", position.getX());
            tag.setInteger("Z", position.getZ());
        }
        if (position != null && visited) {
            tag.setBoolean("Visited", true);
        }
        if (position == null && skipped > 0) {
            tag.setInteger("Skipped", skipped);
        }
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new NBTTagCompound());
        }
        stack.getTagCompound().setTag(TAG, tag);
    }

    public String getBiome() {
        return biome;
    }

    public int getDimension() {
        return dimension;
    }

    @Nullable
    public BlockPos getPosition() {
        return position;
    }

    public boolean isVisited() {
        return visited;
    }

    public int getSkipped() {
        return skipped;
    }

}
