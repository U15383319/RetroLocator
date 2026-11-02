package com.cosmos.retrobiomecompass.network;

import com.cosmos.retrobiomecompass.RetroBiomeCompass;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Server to client: the biomes the compass can look for in the player's dimension (by registry name), opens the
 * selection screen. The server decides, since it knows the dimension's biome provider and its own blacklist. Also
 * which of them aren't known to be in this dimension, see RetroLocaterAPI#isBiomeConfirmedIn.
 */
public class MessageOpenCompass implements IMessage {

    private EnumHand hand;
    private List<String> biomes;
    private Set<String> unconfirmed;

    public MessageOpenCompass() {
    }

    public MessageOpenCompass(EnumHand hand, List<String> biomes, Set<String> unconfirmed) {
        this.hand = hand;
        this.biomes = biomes;
        this.unconfirmed = unconfirmed;
    }

    public EnumHand getHand() {
        return hand;
    }

    public List<String> getBiomes() {
        return Collections.unmodifiableList(biomes);
    }

    public Set<String> getUnconfirmed() {
        return Collections.unmodifiableSet(unconfirmed);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hand = buf.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
        int size = buf.readInt();
        biomes = new ArrayList<>(size);
        unconfirmed = new HashSet<>();
        for (int i = 0; i < size; i++) {
            String biome = ByteBufUtils.readUTF8String(buf);
            biomes.add(biome);
            if (buf.readBoolean()) {
                unconfirmed.add(biome);
            }
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(hand == EnumHand.OFF_HAND);
        buf.writeInt(biomes.size());
        for (String biome : biomes) {
            ByteBufUtils.writeUTF8String(buf, biome);
            buf.writeBoolean(unconfirmed.contains(biome));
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
