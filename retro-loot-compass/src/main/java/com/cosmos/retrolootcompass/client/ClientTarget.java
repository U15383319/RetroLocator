package com.cosmos.retrolootcompass.client;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolootcompass.Tags;
import com.cosmos.retrolootcompass.network.MessageTarget;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;

import javax.annotation.Nullable;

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

    @Nullable
    public static BlockPos get() {
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        return player != null && player.dimension == dimension ? position : null;
    }

    public static boolean isMinecart() {
        return minecart;
    }

    @Nullable
    public static String describe() {
        BlockPos target = get();
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        if (target == null || player == null) {
            return null;
        }
        double dx = target.getX() + 0.5D - player.posX;
        double dz = target.getZ() + 0.5D - player.posZ;
        int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        int dy = target.getY() - (int) Math.floor(player.boundingBox.minY);
        String height = dy < 0 ? I18n.format(Tags.MOD_ID + ".target.below", -dy)
                : dy > 0 ? I18n.format(Tags.MOD_ID + ".target.above", dy) : I18n.format(Tags.MOD_ID + ".target.level");
        String text = I18n.format(Tags.MOD_ID + ".target.where", distance, height);
        return minecart ? text + I18n.format(Tags.MOD_ID + ".target.minecart") : text;
    }

}
