package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrostructurecompass.item.CompassTarget;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Computes the 32-frame needle index for a Structure Compass in 1.7.10, with vanilla-style spring wobble per stack.
 * Frame 16 points straight ahead (angle 0.0), matching the 1.12.2 predicate overrides.
 */
@SideOnly(Side.CLIENT)
public final class CompassAngle {

    private static final Map<ItemStack, Wobble> WOBBLES = new WeakHashMap<>();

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
        CompassTarget target = CompassTarget.read(stack);
        double angle;
        if (target != null && target.getPosition() != null && target.getDimension() == world.provider.dimensionId) {
            double facing = onFrame ? frameRotation((EntityItemFrame) viewer) : viewer.rotationYaw;
            facing = positiveModulo(facing / 360.0D, 1.0D);
            double toTarget = angleTo(target.getPosition(), viewer) / (Math.PI * 2.0D);
            angle = 0.5D - (facing - 0.25D - toTarget);
        } else {
            angle = Math.random();
        }
        if (!onFrame) {
            Wobble state = WOBBLES.computeIfAbsent(stack, k -> new Wobble());
            angle = state.step(world.getTotalWorldTime(), angle);
        }
        double norm = positiveModulo(angle, 1.0D);
        return (Math.floorMod((int) Math.floor(norm * 32.0D + 0.5D), 32) + 16) & 31;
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

    private static final class Wobble {
        double rotation;
        double rota;
        long lastTick = Long.MIN_VALUE;

        double step(long worldTime, double angle) {
            if (worldTime != lastTick) {
                lastTick = worldTime;
                double delta = positiveModulo(angle - rotation + 0.5D, 1.0D) - 0.5D;
                rota += delta * 0.1D;
                rota *= 0.8D;
                rotation = positiveModulo(rotation + rota, 1.0D);
            }
            return rotation;
        }
    }

}
