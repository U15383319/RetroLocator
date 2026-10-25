package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrostructurecompass.item.CompassTarget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItemFrame;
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
 * but towards the compass's target instead of the world spawn. Spins when there is no target in this dimension.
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
        boolean held = holder != null;
        Entity entity = held ? holder : stack.getItemFrame();
        if (world == null) {
            world = entity.world;
        }
        CompassTarget target = CompassTarget.read(stack);
        double angle;
        if (target != null && target.getPosition() != null && target.getDimension() == world.provider.getDimension()) {
            double facing = held ? entity.rotationYaw : frameRotation((EntityItemFrame) entity);
            facing = MathHelper.positiveModulo(facing / 360.0D, 1.0D);
            double toTarget = angleTo(target.getPosition(), entity) / (Math.PI * 2D);
            angle = 0.5D - (facing - 0.25D - toTarget);
        } else {
            angle = Math.random();
        }
        if (held) {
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

    private static double frameRotation(EntityItemFrame frame) {
        return MathHelper.wrapDegrees(180 + frame.facingDirection.getHorizontalIndex() * 90);
    }

    private static double angleTo(BlockPos target, Entity entity) {
        return Math.atan2(target.getZ() + 0.5D - entity.posZ, target.getX() + 0.5D - entity.posX);
    }

}
