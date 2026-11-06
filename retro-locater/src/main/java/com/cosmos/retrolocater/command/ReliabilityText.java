package com.cosmos.retrolocater.command;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;

/**
 * A prediction's reliability as plain text, in Chinese or English. Retro Locator Almanac only runs on the server, so it
 * picks the player's language itself instead of sending translation keys the client may not have.
 */
final class ReliabilityText {

    private ReliabilityText() {
    }

    static String describe(PredictionReliability reliability, boolean chinese) {
        if (reliability.getRatedReliability() == Reliability.EXACT && !reliability.versionDiffers()) {
            return chinese ? "精确" : "exact";
        }
        if (reliability.versionDiffers() && !reliability.hasSameLogic()) {
            return chinese
                    ? String.format("可信度未知：%s 的版本与实测不同（实测于 %s，当前 %s）", reliability.getModName(), reliability.getTestedVersion(), reliability.getLoadedVersion())
                    : String.format("reliability unknown: %s %s differs from the tested %s", reliability.getModName(), reliability.getLoadedVersion(), reliability.getTestedVersion());
        }
        String text = chinese ? "可信度：" + tier(reliability.getReliability(), true) : "reliability: " + tier(reliability.getReliability(), false);
        if (reliability.dependsOnExploration()) {
            text += chinese ? "，取决于探索方式" : ", depends on how the area is explored";
        }
        if (reliability.hasSameLogic()) {
            text += chinese
                    ? String.format("；版本与实测不同（实测于 %s，当前 %s），但逻辑相同", reliability.getTestedVersion(), reliability.getLoadedVersion())
                    : String.format("; version differs (tested %s, now %s) but same logic", reliability.getTestedVersion(), reliability.getLoadedVersion());
        }
        return text;
    }

    static String tier(Reliability reliability, boolean chinese) {
        switch (reliability) {
            case EXACT:
                return chinese ? "精确" : "exact";
            case HIGH:
                return chinese ? "高" : "high";
            case MEDIUM:
                return chinese ? "中" : "medium";
            case LOW:
                return chinese ? "低" : "low";
            case VERY_LOW:
                return chinese ? "极低" : "very low";
            default:
                return chinese ? "未知" : "unknown";
        }
    }

}
