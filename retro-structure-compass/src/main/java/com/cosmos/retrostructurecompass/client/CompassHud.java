package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrostructurecompass.RetroStructureCompassConfig;
import com.cosmos.retrostructurecompass.Tags;
import com.cosmos.retrostructurecompass.item.CompassTarget;
import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * While a Structure Compass with a target is held: shows the structure name, coordinates, and distance in a top corner.
 */
public class CompassHud {

    @SubscribeEvent
    public void onRenderText(RenderGameOverlayEvent.Text event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityClientPlayerMP player = minecraft.thePlayer;
        if (!RetroStructureCompassConfig.client.showHud || player == null || minecraft.gameSettings.showDebugInfo) {
            return;
        }
        ItemStack stack = player.getHeldItem();
        CompassTarget target = stack != null && stack.getItem() instanceof ItemStructureCompass ? CompassTarget.read(stack) : null;
        if (target != null) {
            List<String> lines = new ArrayList<>();
            addLines(lines, target, player);
            draw(minecraft, lines);
        }
    }

    private static void draw(Minecraft minecraft, List<String> lines) {
        FontRenderer font = minecraft.fontRenderer;
        boolean right = RetroStructureCompassConfig.client.hudSide == RetroStructureCompassConfig.HudSide.RIGHT;
        int screenWidth = new ScaledResolution(minecraft, minecraft.displayWidth, minecraft.displayHeight).getScaledWidth();
        int top = 2 + RetroStructureCompassConfig.client.hudLineOffset * font.FONT_HEIGHT;
        for (String line : lines) {
            int width = font.getStringWidth(line);
            int x = right ? screenWidth - 2 - width : 2;
            Gui.drawRect(x - 1, top - 1, x + width + 1, top + font.FONT_HEIGHT - 1, 0x90505050);
            font.drawString(line, x, top, 0xE0E0E0);
            top += font.FONT_HEIGHT;
        }
    }

    private static void addLines(List<String> lines, CompassTarget target, EntityClientPlayerMP player) {
        lines.add(ClientStructureNames.displayName(target.getStructure()));
        if (target.isPredicted()) {
            lines.add(I18n.format(Tags.MOD_ID + (target.isExactUnexplored() ? ".tooltip.unexplored" : ".tooltip.predicted")));
            if (target.getRuledOut() > 0) {
                lines.add(I18n.format(Tags.MOD_ID + ".tooltip.ruled_out", target.getRuledOut()));
            }
            if (target.getReliability() != null) {
                lines.add(ClientReliability.format(target.getReliability()));
            }
        }
        BlockPos position = target.getPosition();
        if (target.isConfirming()) {
            lines.add(I18n.format(Tags.MOD_ID + ".tooltip.confirming"));
            return;
        }
        if (position == null) {
            if (target.getSkipped() > 0) {
                lines.add(I18n.format(Tags.MOD_ID + ".tooltip.exhausted", target.getSkipped()));
            } else {
                lines.add(I18n.format(Tags.MOD_ID + ".tooltip.not_found"));
            }
            return;
        }
        lines.add(I18n.format(Tags.MOD_ID + ".hud.position", position.getX(), position.getZ()));
        if (target.getDimension() != player.worldObj.provider.dimensionId) {
            lines.add(I18n.format(Tags.MOD_ID + ".tooltip.other_dimension"));
        } else {
            double dx = position.getX() + 0.5 - player.posX;
            double dz = position.getZ() + 0.5 - player.posZ;
            lines.add(I18n.format(Tags.MOD_ID + ".hud.distance", (int) Math.sqrt(dx * dx + dz * dz)));
            if (target.isVisited()) {
                lines.add(I18n.format(Tags.MOD_ID + ".tooltip.visited"));
            }
        }
    }

}
