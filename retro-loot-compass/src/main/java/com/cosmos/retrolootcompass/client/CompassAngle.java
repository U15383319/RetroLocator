package com.cosmos.retrolootcompass.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.IItemPropertyGetter;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;

/**
 * The "angle" property the item models switch frames on, computed like vanilla's compass (including the wobble)
 * but towards the target. Spins without one, and in anyone else's hands or in item frames, whose targets this
 * client doesn't know.
 */
@SideOnly(Side.CLIENT)
public class CompassAngle implements IItemPropertyGetter {

    private double rotation;
    private double rota;
    private long lastUpdateTick;

    @Override
    public float apply(ItemStack stack, @Nullable World world, @Nullable EntityLivingBase holder) {
        if (holder == null && !stack.isOnItemFrame()) {
            return 0.0F;
        }
        Entity entity = holder != null ? holder : stack.getItemFrame();
        if (world == null) {
            world = entity.world;
        }
        BlockPos target = holder == Minecraft.getMinecraft().player ? ClientTarget.get() : null;
        double angle;
        if (target != null) {
            double facing = MathHelper.positiveModulo(entity.rotationYaw / 360.0D, 1.0D);
            double toTarget = Math.atan2(target.getZ() + 0.5D - entity.posZ, target.getX() + 0.5D - entity.posX) / (Math.PI * 2D);
            angle = 0.5D - (facing - 0.25D - toTarget);
        } else {
            angle = Math.random();
        }
        if (holder != null) {
            angle = wobble(world, angle);
        }
        return MathHelper.positiveModulo((float) angle, 1.0F);
    }

    private double wobble(World world, double angle) {
        if (world.getTotalWorldTime() != lastUpdateTick) {
            lastUpdateTick = world.getTotalWorldTime();
            double delta = MathHelper.positiveModulo(angle - rotation + 0.5D, 1.0D) - 0.5D;
            rota += delta * 0.1D;
            rota *= 0.8D;
            rotation = MathHelper.positiveModulo(rotation + rota, 1.0D);
        }
        return rotation;
    }

}
