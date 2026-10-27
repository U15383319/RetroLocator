package com.cosmos.retrolocater.command;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;

/**
 * A prediction's reliability as plain text, in Chinese or English. Retro Locater only runs on the server, so it
 * picks the player's language itself instead of sending translation keys the client may not have.
 */
final class ReliabilityText {

    private ReliabilityText() {
    }

    static String describe(PredictionReliability reliability, boolean chinese) {
        if (reliability.versionDiffers()) {
            return chinese
                    ? String.format("可信度未知：%s 的版本与实测不同（实测于 %s，当前 %s）", reliability.getModName(), reliability.getTestedVersion(), reliability.getLoadedVersion())
                    : String.format("reliability unknown: %s %s differs from the tested %s", reliability.getModName(), reliability.getLoadedVersion(), reliability.getTestedVersion());
        }
        String text = chinese ? "可信度：" + tier(reliability.getReliability(), true) : "reliability: " + tier(reliability.getReliability(), false);
        if (reliability.dependsOnExploration()) {
            text += chinese ? "，取决于探索方式" : ", depends on how the area is explored";
        }
        return text;
    }

    private static String tier(Reliability reliability, boolean chinese) {
        switch (reliability) {
            case HIGH:
                return chinese ? "高" : "high";
            case MEDIUM:
                return chinese ? "中" : "medium";
            case LOW:
                return chinese ? "低" : "low";
            default:
                return chinese ? "未知" : "unknown";
        }
    }

}
