package com.cosmos.retrostructurecompass.network;

import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

public class MessageClearHistory implements IMessage {

    private String structure;

    public MessageClearHistory() {
    }

    public MessageClearHistory(String structure) {
        this.structure = structure == null ? "" : structure;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        structure = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, structure);
    }

    public static class Handler implements IMessageHandler<MessageClearHistory, IMessage> {

        @Override
        public IMessage onMessage(MessageClearHistory message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ItemStructureCompass.clearHistory(player, message.structure);
            return null;
        }

    }

}
