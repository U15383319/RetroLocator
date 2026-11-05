package com.cosmos.retrostructurecompass.client;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrostructurecompass.ReliabilityCodec;
import com.cosmos.retrostructurecompass.Tags;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextFormatting;

/**
 * A prediction's reliability in the player's language, see {@link ReliabilityCodec#component}
 */
public final class ClientReliability {

    private ClientReliability() {
    }

    /**
     * "Reliability: medium", coloured by tier
     */
    public static String format(PredictionReliability reliability) {
        return format(reliability, false);
    }

    /**
     * @param brief leave out the versions, for the structure list where the line is short
     */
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
        return color(reliability.getReliability()) + text + TextFormatting.RESET;
    }

    private static TextFormatting color(Reliability reliability) {
        switch (reliability) {
            case EXACT:
                return TextFormatting.AQUA;
            case HIGH:
                return TextFormatting.GREEN;
            case MEDIUM:
                return TextFormatting.YELLOW;
            case LOW:
                return TextFormatting.RED;
            case VERY_LOW:
                return TextFormatting.DARK_RED;
            default:
                return TextFormatting.GRAY;
        }
    }

}
