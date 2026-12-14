package com.cosmos.retrolootcompass.client;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolootcompass.RetroLootCompassConfig;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityMinecartContainer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * Outlines the Loot Compass's target through walls for a few seconds after right-clicking.
 */
@SideOnly(Side.CLIENT)
public final class TargetHighlight {

    public static final TargetHighlight INSTANCE = new TargetHighlight();

    private static long until;

    private TargetHighlight() {
    }

    static void start() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.theWorld != null) {
            until = minecraft.theWorld.getTotalWorldTime() + RetroLootCompassConfig.highlightSeconds * 20L;
        }
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        BlockPos target = ClientTarget.get();
        EntityLivingBase viewer = minecraft.renderViewEntity;
        if (target == null || viewer == null || minecraft.theWorld == null || minecraft.theWorld.getTotalWorldTime() >= until) {
            return;
        }
        double x = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * event.partialTicks;
        double y = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * event.partialTicks;
        double z = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * event.partialTicks;
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
                target.getX(), target.getY(), target.getZ(),
                target.getX() + 1.0D, target.getY() + 1.0D, target.getZ() + 1.0D);
        if (ClientTarget.isMinecart()) {
            List<EntityMinecartContainer> carts = minecraft.theWorld.getEntitiesWithinAABB(
                    EntityMinecartContainer.class, box.expand(1.0D, 1.0D, 1.0D));
            if (!carts.isEmpty() && carts.get(0).boundingBox != null) {
                box = carts.get(0).boundingBox;
            }
        }
        box = box.expand(0.002D, 0.002D, 0.002D).getOffsetBoundingBox(-x, -y, -z);

        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

        drawFilledBox(box, 1.0F, 0.8F, 0.2F, 0.2F);

        GL11.glLineWidth(3.0F);
        GL11.glColor4f(1.0F, 0.8F, 0.2F, 1.0F);
        RenderGlobal.drawOutlinedBoundingBox(box, 0xFFCC33);
        GL11.glLineWidth(1.0F);

        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glPopMatrix();
    }

    private static void drawFilledBox(AxisAlignedBB box, float r, float g, float b, float a) {
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        t.setColorRGBA_F(r, g, b, a);
        // Bottom
        t.addVertex(box.minX, box.minY, box.minZ);
        t.addVertex(box.maxX, box.minY, box.minZ);
        t.addVertex(box.maxX, box.minY, box.maxZ);
        t.addVertex(box.minX, box.minY, box.maxZ);
        // Top
        t.addVertex(box.minX, box.maxY, box.maxZ);
        t.addVertex(box.maxX, box.maxY, box.maxZ);
        t.addVertex(box.maxX, box.maxY, box.minZ);
        t.addVertex(box.minX, box.maxY, box.minZ);
        // North
        t.addVertex(box.minX, box.minY, box.minZ);
        t.addVertex(box.minX, box.maxY, box.minZ);
        t.addVertex(box.maxX, box.maxY, box.minZ);
        t.addVertex(box.maxX, box.minY, box.minZ);
        // South
        t.addVertex(box.maxX, box.minY, box.maxZ);
        t.addVertex(box.maxX, box.maxY, box.maxZ);
        t.addVertex(box.minX, box.maxY, box.maxZ);
        t.addVertex(box.minX, box.minY, box.maxZ);
        // West
        t.addVertex(box.minX, box.minY, box.maxZ);
        t.addVertex(box.minX, box.maxY, box.maxZ);
        t.addVertex(box.minX, box.maxY, box.minZ);
        t.addVertex(box.minX, box.minY, box.minZ);
        // East
        t.addVertex(box.maxX, box.minY, box.minZ);
        t.addVertex(box.maxX, box.maxY, box.minZ);
        t.addVertex(box.maxX, box.maxY, box.maxZ);
        t.addVertex(box.maxX, box.minY, box.maxZ);
        t.draw();
    }

}
