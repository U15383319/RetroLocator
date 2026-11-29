package com.cosmos.retrostructurecompass.network;

import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Client to server: clear the player's visited/skipped structure history for one structure (or for the whole
 * dimension when {@code structure} is empty), then refresh the compass screen.
 */
public class MessageClearHistory implements IMessage {

    private EnumHand hand;
    private String structure;

    public MessageClearHistory() {
    }

    /**
     * @param structure structure id to reset, or empty string to clear every structure in the current dimension
     */
    public MessageClearHistory(EnumHand hand, String structure) {
        this.hand = hand;
        this.structure = structure == null ? "" : structure;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hand = buf.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
        structure = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(hand == EnumHand.OFF_HAND);
        ByteBufUtils.writeUTF8String(buf, structure);
    }

    public static class Handler implements IMessageHandler<MessageClearHistory, IMessage> {

        @Override
        public IMessage onMessage(MessageClearHistory message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> ItemStructureCompass.clearHistory(player, message.hand, message.structure));
            return null;
        }

    }

}
