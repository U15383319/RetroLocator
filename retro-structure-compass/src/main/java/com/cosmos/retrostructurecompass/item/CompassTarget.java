package com.cosmos.retrostructurecompass.item;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrostructurecompass.ReliabilityCodec;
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
    private final boolean predicted;
    @Nullable
    private final PredictionReliability reliability;
    private final boolean confirming;
    private final int ruledOut;
    private final boolean visited;
    private final int skipped;

    private CompassTarget(String structure, int dimension, @Nullable BlockPos position, boolean predicted, @Nullable PredictionReliability reliability,
                          boolean confirming, int ruledOut, boolean visited, int skipped) {
        this.structure = structure;
        this.dimension = dimension;
        this.position = position;
        this.predicted = predicted;
        this.reliability = reliability;
        this.confirming = confirming;
        this.ruledOut = ruledOut;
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
        PredictionReliability reliability = tag.hasKey("Reliability") ? ReliabilityCodec.fromNBT(tag.getCompoundTag("Reliability")) : null;
        return new CompassTarget(tag.getString("Structure"), tag.getInteger("Dimension"), position, tag.getBoolean("Predicted"), reliability,
                tag.getBoolean("Confirming"), tag.getInteger("RuledOut"), position != null && tag.getBoolean("Visited"),
                position == null ? tag.getInteger("Skipped") : 0);
    }

    /**
     * @param position  null when no such structure was found
     * @param predicted   whether the position is only predicted from the seed and may not exist
     * @param reliability for a predicted position, how far the prediction can be trusted
     */
    public static void write(ItemStack stack, String structure, int dimension, @Nullable BlockPos position, boolean predicted,
                             @Nullable PredictionReliability reliability) {
        write(stack, structure, dimension, position, predicted, reliability, 0, false, 0);
    }

    /**
     * @param ruledOut for a predicted position, how many predictions confirming generated and found empty before
     *                 giving up on it
     */
    public static void write(ItemStack stack, String structure, int dimension, @Nullable BlockPos position, boolean predicted,
                             @Nullable PredictionReliability reliability, int ruledOut) {
        write(stack, structure, dimension, position, predicted, reliability, ruledOut, false, 0);
    }

    /**
     * Records that no further unsearched structure was found after skipping {@code skipped} previously recorded ones.
     */
    public static void writeExhausted(ItemStack stack, String structure, int dimension, int skipped) {
        write(stack, structure, dimension, null, false, null, 0, false, skipped);
    }

    /**
     * Marks an existing target as arrived at / visited without disturbing its coordinates or reliability metadata.
     */
    public static void markVisited(ItemStack stack, CompassTarget target) {
        if (target.getPosition() == null) {
            return;
        }
        write(stack, target.getStructure(), target.getDimension(), target.getPosition(), target.isPredicted(), target.getReliability(),
                target.getRuledOut(), true, 0);
    }

    private static void write(ItemStack stack, String structure, int dimension, @Nullable BlockPos position, boolean predicted,
                              @Nullable PredictionReliability reliability, int ruledOut, boolean visited, int skipped) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("Structure", structure);
        tag.setInteger("Dimension", dimension);
        tag.setBoolean("Found", position != null);
        tag.setBoolean("Predicted", position != null && predicted);
        if (position != null) {
            tag.setInteger("X", position.getX());
            tag.setInteger("Z", position.getZ());
        }
        if (position != null && predicted && reliability != null) {
            tag.setTag("Reliability", ReliabilityCodec.toNBT(reliability));
        }
        if (position != null && predicted && ruledOut > 0) {
            tag.setInteger("RuledOut", ruledOut);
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

    /**
     * Marks the compass as busy: the server is generating the area around a prediction to see whether the
     * structure is really there, the result comes a few ticks later
     */
    public static void writeConfirming(ItemStack stack, String structure, int dimension) {
        write(stack, structure, dimension, null, false, null);
        stack.getTagCompound().getCompoundTag(TAG).setBoolean("Confirming", true);
    }

    /**
     * For a predicted position, how many predictions confirming found empty before giving up and pointing here
     */
    public int getRuledOut() {
        return ruledOut;
    }

    public boolean isConfirming() {
        return confirming;
    }

    /**
     * Whether the player has already arrived near this target and it was recorded in their visited history.
     */
    public boolean isVisited() {
        return visited;
    }

    /**
     * When {@link #getPosition()} is null, how many previously recorded structures were skipped before finding none.
     */
    public int getSkipped() {
        return skipped;
    }

    /**
     * Whether the position is only predicted from the seed: the chunks there haven't generated, and the mod may
     * still decide against the structure
     */
    public boolean isPredicted() {
        return predicted;
    }

    /**
     * Whether the position is exact and only hasn't generated yet: the structure is there for sure
     */
    public boolean isExactUnexplored() {
        return predicted && reliability != null && reliability.getReliability() == Reliability.EXACT;
    }

    /**
     * For a predicted position, how far the prediction can be trusted
     */
    @Nullable
    public PredictionReliability getReliability() {
        return predicted ? reliability : null;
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
