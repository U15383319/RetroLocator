package com.cosmos.retrobiomecompass.network;

import com.cosmos.retrobiomecompass.item.ItemBiomeCompass;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Client to server: clears this player's visited history for one biome (or the whole dimension when {@code biome} is
 * empty) in their current dimension, then refreshes the open compass screen.
 */
public class MessageClearHistory implements IMessage {

    private static final int MAX_ID_LENGTH = 256;

    private EnumHand hand;
    private String biome;

    public MessageClearHistory() {
    }

    public MessageClearHistory(EnumHand hand, String biome) {
        this.hand = hand;
        this.biome = biome;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hand = buf.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
        biome = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(hand == EnumHand.OFF_HAND);
        ByteBufUtils.writeUTF8String(buf, biome);
    }

    public static class Handler implements IMessageHandler<MessageClearHistory, IMessage> {

        @Override
        public IMessage onMessage(MessageClearHistory message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            if (message.biome.length() > MAX_ID_LENGTH) {
                return null;
            }
            player.getServerWorld().addScheduledTask(() -> ItemBiomeCompass.clearHistory(player, message.hand, message.biome));
            return null;
        }

    }

}
