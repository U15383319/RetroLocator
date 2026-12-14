package com.cosmos.retrostructurecompass;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;
import cpw.mods.fml.common.network.ByteBufUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Carries a prediction's reliability in packets and compass NBT, and formats server-side chat messages.
 */
public final class ReliabilityCodec {

    private static final Reliability[] TIERS = Reliability.values();
    private static final Reliability[] LEGACY_TIERS = {Reliability.HIGH, Reliability.MEDIUM, Reliability.LOW, Reliability.UNKNOWN};

    private ReliabilityCodec() {
    }

    public static void write(ByteBuf buf, @Nullable PredictionReliability reliability) {
        buf.writeBoolean(reliability != null);
        if (reliability != null) {
            buf.writeByte(reliability.getRatedReliability().ordinal());
            buf.writeBoolean(reliability.dependsOnExploration());
            ByteBufUtils.writeUTF8String(buf, reliability.getModName());
            ByteBufUtils.writeUTF8String(buf, orEmpty(reliability.getTestedVersion()));
            ByteBufUtils.writeUTF8String(buf, orEmpty(reliability.getLoadedVersion()));
            buf.writeBoolean(reliability.hasSameLogic());
        }
    }

    @Nullable
    public static PredictionReliability read(ByteBuf buf) {
        if (!buf.readBoolean()) {
            return null;
        }
        Reliability rated = tier(buf.readByte());
        boolean exploration = buf.readBoolean();
        String mod = ByteBufUtils.readUTF8String(buf);
        String tested = orNull(ByteBufUtils.readUTF8String(buf));
        String loaded = orNull(ByteBufUtils.readUTF8String(buf));
        return new PredictionReliability(rated, exploration, mod, tested, loaded, buf.readBoolean());
    }

    public static NBTTagCompound toNBT(PredictionReliability reliability) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("Tier", reliability.getRatedReliability().name());
        tag.setBoolean("Exploration", reliability.dependsOnExploration());
        tag.setString("Mod", reliability.getModName());
        tag.setString("Tested", orEmpty(reliability.getTestedVersion()));
        tag.setString("Loaded", orEmpty(reliability.getLoadedVersion()));
        tag.setBoolean("SameLogic", reliability.hasSameLogic());
        return tag;
    }

    public static PredictionReliability fromNBT(NBTTagCompound tag) {
        return new PredictionReliability(savedTier(tag), tag.getBoolean("Exploration"), tag.getString("Mod"),
                orNull(tag.getString("Tested")), orNull(tag.getString("Loaded")), tag.getBoolean("SameLogic"));
    }

    private static Reliability savedTier(NBTTagCompound tag) {
        if (tag.hasKey("Tier")) {
            try {
                return Reliability.valueOf(tag.getString("Tier"));
            } catch (IllegalArgumentException e) {
                return Reliability.UNKNOWN;
            }
        }
        int legacy = tag.getByte("Rated");
        return legacy >= 0 && legacy < LEGACY_TIERS.length ? LEGACY_TIERS[legacy] : Reliability.UNKNOWN;
    }

    public static IChatComponent component(PredictionReliability reliability) {
        if (reliability.versionDiffers() && !reliability.hasSameLogic()) {
            return new ChatComponentTranslation(Tags.MOD_ID + ".reliability.version", reliability.getModName(), reliability.getTestedVersion(),
                    reliability.getLoadedVersion());
        }
        IChatComponent text = new ChatComponentTranslation(Tags.MOD_ID + ".reliability",
                new ChatComponentTranslation(Tags.MOD_ID + ".tier." + key(reliability.getReliability())));
        if (reliability.dependsOnExploration()) {
            text = new ChatComponentTranslation(Tags.MOD_ID + ".reliability.exploration", text);
        }
        return reliability.hasSameLogic()
                ? new ChatComponentTranslation(Tags.MOD_ID + ".reliability.same_logic", text, reliability.getTestedVersion(), reliability.getLoadedVersion())
                : text;
    }

    public static String key(Reliability reliability) {
        return reliability.name().toLowerCase(Locale.ROOT);
    }

    private static Reliability tier(int ordinal) {
        return ordinal >= 0 && ordinal < TIERS.length ? TIERS[ordinal] : Reliability.UNKNOWN;
    }

    private static String orEmpty(@Nullable String text) {
        return text == null ? "" : text;
    }

    @Nullable
    private static String orNull(String text) {
        return text.isEmpty() ? null : text;
    }

}
