package com.cosmos.retrostructurecompass;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.fml.common.network.ByteBufUtils;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Carries a prediction's reliability (see Retro Locater's PredictionReliability) to the client, in packets and in
 * the compass's NBT, and words it for messages the server sends.
 */
public final class ReliabilityCodec {

    private static final Reliability[] TIERS = Reliability.values();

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
        }
    }

    @Nullable
    public static PredictionReliability read(ByteBuf buf) {
        if (!buf.readBoolean()) {
            return null;
        }
        Reliability rated = tier(buf.readByte());
        boolean exploration = buf.readBoolean();
        return new PredictionReliability(rated, exploration, ByteBufUtils.readUTF8String(buf), orNull(ByteBufUtils.readUTF8String(buf)),
                orNull(ByteBufUtils.readUTF8String(buf)));
    }

    public static NBTTagCompound toNBT(PredictionReliability reliability) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setByte("Rated", (byte) reliability.getRatedReliability().ordinal());
        tag.setBoolean("Exploration", reliability.dependsOnExploration());
        tag.setString("Mod", reliability.getModName());
        tag.setString("Tested", orEmpty(reliability.getTestedVersion()));
        tag.setString("Loaded", orEmpty(reliability.getLoadedVersion()));
        return tag;
    }

    public static PredictionReliability fromNBT(NBTTagCompound tag) {
        return new PredictionReliability(tier(tag.getByte("Rated")), tag.getBoolean("Exploration"), tag.getString("Mod"),
                orNull(tag.getString("Tested")), orNull(tag.getString("Loaded")));
    }

    /**
     * "Reliability: medium", translated by each client
     */
    public static ITextComponent component(PredictionReliability reliability) {
        if (reliability.versionDiffers()) {
            return new TextComponentTranslation(Tags.MOD_ID + ".reliability.version", reliability.getModName(), reliability.getTestedVersion(),
                    reliability.getLoadedVersion());
        }
        ITextComponent text = new TextComponentTranslation(Tags.MOD_ID + ".reliability",
                new TextComponentTranslation(Tags.MOD_ID + ".tier." + key(reliability.getReliability())));
        return reliability.dependsOnExploration() ? new TextComponentTranslation(Tags.MOD_ID + ".reliability.exploration", text) : text;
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
