package com.cosmos.retrolootcompass.client;

import com.cosmos.retrolootcompass.RetroLootCompassConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityMinecartContainer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * Outlines the compass's target through walls for a few seconds after a right-click, like Looter's Compass's glow.
 */
@SideOnly(Side.CLIENT)
public final class TargetHighlight {

    private static long until;

    private TargetHighlight() {
    }

    static void start() {
        Minecraft minecraft = Minecraft.getMinecraft();
        until = minecraft.world.getTotalWorldTime() + RetroLootCompassConfig.highlightSeconds * 20L;
    }

    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        BlockPos target = ClientTarget.get();
        Entity viewer = minecraft.getRenderViewEntity();
        if (target == null || viewer == null || minecraft.world == null || minecraft.world.getTotalWorldTime() >= until) {
            return;
        }
        double x = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * event.getPartialTicks();
        double y = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * event.getPartialTicks();
        double z = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * event.getPartialTicks();
        AxisAlignedBB box = new AxisAlignedBB(target);
        if (ClientTarget.isMinecart()) {
            // The cart itself, as it is now
            List<EntityMinecartContainer> carts = minecraft.world.getEntitiesWithinAABB(EntityMinecartContainer.class, box.grow(1.0D));
            if (!carts.isEmpty()) {
                box = carts.get(0).getEntityBoundingBox();
            }
        }
        box = box.grow(0.002D).offset(-x, -y, -z);
        GlStateManager.pushMatrix();
        GlStateManager.disableDepth();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderGlobal.renderFilledBox(box, 1.0F, 0.8F, 0.2F, 0.2F);
        GL11.glLineWidth(3.0F);
        RenderGlobal.drawSelectionBoundingBox(box, 1.0F, 0.8F, 0.2F, 1.0F);
        GL11.glLineWidth(1.0F);
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.popMatrix();
    }

}
