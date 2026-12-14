package com.cosmos.retrolootcompass.client;

import com.cosmos.retrolocater.api.BlockPos;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

@SideOnly(Side.CLIENT)
public final class CompassAngle {

    private static double rotation;
    private static double rota;
    private static long lastTick = Long.MIN_VALUE;

    private CompassAngle() {
    }

    public static int frameFor(ItemStack stack) {
        if (stack == null) {
            return 16;
        }
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = stack.isOnItemFrame() ? stack.getItemFrame() : mc.thePlayer;
        World world = viewer != null ? viewer.worldObj : mc.theWorld;
        if (viewer == null || world == null) {
            return 16;
        }
        boolean onFrame = stack.isOnItemFrame();
        BlockPos target = ClientTarget.get();
        double angle;
        if (target != null) {
            double facing = onFrame ? frameRotation((EntityItemFrame) viewer) : viewer.rotationYaw;
            facing = positiveModulo(facing / 360.0D, 1.0D);
            double toTarget = angleTo(target, viewer) / (Math.PI * 2.0D);
            angle = 0.5D - (facing - 0.25D - toTarget);
        } else {
            angle = Math.random();
        }
        if (!onFrame) {
            angle = wobble(world.getTotalWorldTime(), angle);
        }
        double norm = positiveModulo(angle, 1.0D);
        return (Math.floorMod((int) Math.floor(norm * 32.0D + 0.5D), 32) + 16) & 31;
    }

    private static double wobble(long worldTime, double angle) {
        if (worldTime != lastTick) {
            lastTick = worldTime;
            double delta = positiveModulo(angle - rotation + 0.5D, 1.0D) - 0.5D;
            rota += delta * 0.1D;
            rota *= 0.8D;
            rotation = positiveModulo(rotation + rota, 1.0D);
        }
        return rotation;
    }

    private static double frameRotation(EntityItemFrame frame) {
        return MathHelper.wrapAngleTo180_double(180 + frame.hangingDirection * 90);
    }

    private static double angleTo(BlockPos target, Entity entity) {
        return Math.atan2(target.getZ() + 0.5D - entity.posZ, target.getX() + 0.5D - entity.posX);
    }

    private static double positiveModulo(double value, double mod) {
        return ((value % mod) + mod) % mod;
    }

}
