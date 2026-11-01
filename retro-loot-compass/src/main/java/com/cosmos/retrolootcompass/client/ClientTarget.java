package com.cosmos.retrolootcompass.client;

import com.cosmos.retrolootcompass.Tags;
import com.cosmos.retrolootcompass.network.MessageTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;

/**
 * What this player's loot compasses point at, as the server last said. Every compass the player carries points
 * at the same target, since the search is per player.
 */
@SideOnly(Side.CLIENT)
public final class ClientTarget {

    @Nullable
    private static BlockPos position;
    private static boolean minecart;
    private static int dimension;

    private ClientTarget() {
    }

    static void set(MessageTarget message) {
        position = message.getPosition();
        minecart = message.isMinecart();
        dimension = message.getDimension();
    }

    /**
     * The target in the player's current dimension, null if none
     */
    @Nullable
    public static BlockPos get() {
        EntityPlayer player = Minecraft.getMinecraft().player;
        return player != null && player.dimension == dimension ? position : null;
    }

    public static boolean isMinecart() {
        return minecart;
    }

    /**
     * "About 12 blocks away, 8 blocks down", null without a target
     */
    @Nullable
    public static String describe() {
        BlockPos target = get();
        EntityPlayer player = Minecraft.getMinecraft().player;
        if (target == null || player == null) {
            return null;
        }
        double dx = target.getX() + 0.5D - player.posX;
        double dz = target.getZ() + 0.5D - player.posZ;
        int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        int dy = target.getY() - (int) Math.floor(player.posY);
        String height = dy < 0 ? I18n.format(Tags.MOD_ID + ".target.below", -dy)
                : dy > 0 ? I18n.format(Tags.MOD_ID + ".target.above", dy) : I18n.format(Tags.MOD_ID + ".target.level");
        String text = I18n.format(Tags.MOD_ID + ".target.where", distance, height);
        return minecart ? text + I18n.format(Tags.MOD_ID + ".target.minecart") : text;
    }

}
