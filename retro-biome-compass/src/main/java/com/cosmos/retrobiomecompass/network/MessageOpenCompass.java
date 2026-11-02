package com.cosmos.retrobiomecompass.network;

import com.cosmos.retrobiomecompass.RetroBiomeCompass;
import com.cosmos.retrolocater.api.BiomeStatus;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Server to client: the biomes the compass can look for in the player's dimension (by registry name), opens the
 * selection screen. The server decides, since it knows the dimension's biome provider and its own blacklist. Also
 * what is known about each of them, see RetroLocaterAPI#biomeStatus.
 */
public class MessageOpenCompass implements IMessage {

    private EnumHand hand;
    private List<String> biomes;
    private Map<String, BiomeStatus> statuses;

    public MessageOpenCompass() {
    }

    public MessageOpenCompass(EnumHand hand, List<String> biomes, Map<String, BiomeStatus> statuses) {
        this.hand = hand;
        this.biomes = biomes;
        this.statuses = statuses;
    }

    public EnumHand getHand() {
        return hand;
    }

    public List<String> getBiomes() {
        return Collections.unmodifiableList(biomes);
    }

    public BiomeStatus getStatus(String biome) {
        return statuses.getOrDefault(biome, BiomeStatus.CONFIRMED);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hand = buf.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
        int size = buf.readInt();
        biomes = new ArrayList<>(size);
        statuses = new HashMap<>();
        BiomeStatus[] values = BiomeStatus.values();
        for (int i = 0; i < size; i++) {
            String biome = ByteBufUtils.readUTF8String(buf);
            biomes.add(biome);
            int status = buf.readByte();
            statuses.put(biome, status < values.length ? values[status] : BiomeStatus.CONFIRMED);
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(hand == EnumHand.OFF_HAND);
        buf.writeInt(biomes.size());
        for (String biome : biomes) {
            ByteBufUtils.writeUTF8String(buf, biome);
            buf.writeByte(getStatus(biome).ordinal());
        }
    }

    public static class Handler implements IMessageHandler<MessageOpenCompass, IMessage> {

        @Override
        public IMessage onMessage(MessageOpenCompass message, MessageContext ctx) {
            RetroBiomeCompass.proxy.openCompassScreen(message);
            return null;
        }

    }

}
