package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrostructurecompass.ReliabilityCodec;
import com.cosmos.retrostructurecompass.Tags;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.EnumChatFormatting;

public final class ClientReliability {

    private ClientReliability() {
    }

    public static String format(PredictionReliability reliability) {
        return format(reliability, false);
    }

    public static String format(PredictionReliability reliability, boolean brief) {
        String text;
        if (reliability.getRatedReliability() == Reliability.EXACT && !reliability.versionDiffers()) {
            text = I18n.format(Tags.MOD_ID + ".tier.exact");
        } else if (reliability.versionDiffers() && !reliability.hasSameLogic()) {
            text = brief ? I18n.format(Tags.MOD_ID + ".reliability.version.brief")
                    : I18n.format(Tags.MOD_ID + ".reliability.version", reliability.getModName(), reliability.getTestedVersion(), reliability.getLoadedVersion());
        } else {
            text = I18n.format(Tags.MOD_ID + ".reliability", I18n.format(Tags.MOD_ID + ".tier." + ReliabilityCodec.key(reliability.getReliability())));
            if (reliability.dependsOnExploration()) {
                text = I18n.format(Tags.MOD_ID + ".reliability.exploration", text);
            }
            if (reliability.hasSameLogic()) {
                text = brief ? I18n.format(Tags.MOD_ID + ".reliability.same_logic.brief", text)
                        : I18n.format(Tags.MOD_ID + ".reliability.same_logic", text, reliability.getTestedVersion(), reliability.getLoadedVersion());
            }
        }
        return color(reliability.getReliability()) + text + EnumChatFormatting.RESET;
    }

    private static EnumChatFormatting color(Reliability reliability) {
        switch (reliability) {
            case EXACT:
                return EnumChatFormatting.AQUA;
            case HIGH:
                return EnumChatFormatting.GREEN;
            case MEDIUM:
                return EnumChatFormatting.YELLOW;
            case LOW:
                return EnumChatFormatting.RED;
            case VERY_LOW:
                return EnumChatFormatting.DARK_RED;
            default:
                return EnumChatFormatting.GRAY;
        }
    }

}
