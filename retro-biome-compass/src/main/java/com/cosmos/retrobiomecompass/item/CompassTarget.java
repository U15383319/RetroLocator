package com.cosmos.retrobiomecompass.item;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;

/**
 * What a compass is searching for, kept in the item's NBT so it travels with the item and syncs to the client.
 */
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
    public static CompassTarget read(ItemStack stack) {
        NBTTagCompound root = stack.getTagCompound();
        if (root == null || !root.hasKey(TAG)) {
            return null;
        }
        NBTTagCompound tag = root.getCompoundTag(TAG);
        BlockPos position = tag.getBoolean("Found") ? new BlockPos(tag.getInteger("X"), 0, tag.getInteger("Z")) : null;
        return new CompassTarget(tag.getString("Biome"), tag.getInteger("Dimension"), position, tag.getBoolean("Visited"), tag.getInteger("Skipped"));
    }

    /**
     * @param position null when the biome wasn't found within the search radius
     */
    public static void write(ItemStack stack, String biome, int dimension, @Nullable BlockPos position) {
        write(stack, biome, dimension, position, false, 0);
    }

    /**
     * Stores that no more unvisited patches of this biome were found within search range after skipping {@code skipped}
     * visited ones.
     */
    public static void writeExhausted(ItemStack stack, String biome, int dimension, int skipped) {
        write(stack, biome, dimension, null, false, Math.max(0, skipped));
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
        if (visited) {
            tag.setBoolean("Visited", true);
        }
        if (skipped > 0) {
            tag.setInteger("Skipped", skipped);
        }
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new NBTTagCompound());
        }
        stack.getTagCompound().setTag(TAG, tag);
    }

    /**
     * Marks the current target on this compass as already visited without changing its position
     */
    public static void markVisited(ItemStack stack) {
        NBTTagCompound root = stack.getTagCompound();
        if (root != null && root.hasKey(TAG)) {
            root.getCompoundTag(TAG).setBoolean("Visited", true);
        }
    }

    /**
     * The biome's registry name
     */
    public String getBiome() {
        return biome;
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

    /**
     * Whether the player has already arrived at or teleported to this target
     */
    public boolean isVisited() {
        return visited;
    }

    /**
     * When {@link #getPosition()} is null because every patch in range had already been visited, how many were skipped
     */
    public int getSkipped() {
        return skipped;
    }

}
