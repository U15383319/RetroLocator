package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrostructurecompass.RetroStructureCompassConfig;
import com.cosmos.retrostructurecompass.Tags;
import com.cosmos.retrostructurecompass.item.CompassTarget;
import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * While a compass with a target is held: the structure's name, its coordinates and the distance to it, in a top corner (top left by default).
 */
public class CompassHud {

    @SubscribeEvent
    public void onRenderText(RenderGameOverlayEvent.Text event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayerSP player = minecraft.player;
        if (!RetroStructureCompassConfig.client.showHud || player == null || minecraft.gameSettings.showDebugInfo) {
            return;
        }
        for (EnumHand hand : EnumHand.values()) {
            ItemStack stack = player.getHeldItem(hand);
            CompassTarget target = stack.getItem() instanceof ItemStructureCompass ? CompassTarget.read(stack) : null;
            if (target != null) {
                List<String> lines = new ArrayList<>();
                addLines(lines, target, player);
                draw(minecraft, lines);
                return;
            }
        }
    }

    /**
     * Like the debug screen's text, a dark box behind each line, in the corner the config picks
     */
    private static void draw(Minecraft minecraft, List<String> lines) {
        FontRenderer font = minecraft.fontRenderer;
        boolean right = RetroStructureCompassConfig.client.hudSide == RetroStructureCompassConfig.HudSide.RIGHT;
        int screenWidth = new ScaledResolution(minecraft).getScaledWidth();
        int top = 2 + RetroStructureCompassConfig.client.hudLineOffset * font.FONT_HEIGHT;
        for (String line : lines) {
            int width = font.getStringWidth(line);
            int x = right ? screenWidth - 2 - width : 2;
            Gui.drawRect(x - 1, top - 1, x + width + 1, top + font.FONT_HEIGHT - 1, 0x90505050);
            font.drawString(line, x, top, 0xE0E0E0);
            top += font.FONT_HEIGHT;
        }
    }

    private static void addLines(List<String> lines, CompassTarget target, EntityPlayerSP player) {
        lines.add(ClientStructureNames.displayName(target.getStructure()));
        if (target.isPredicted()) {
            // An exact position is there for sure, it only hasn't generated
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
        if (target.getDimension() != player.world.provider.getDimension()) {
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
