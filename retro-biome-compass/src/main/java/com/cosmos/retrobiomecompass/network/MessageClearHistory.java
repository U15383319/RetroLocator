package com.cosmos.retrobiomecompass.network;

import com.cosmos.retrobiomecompass.item.ItemBiomeCompass;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

public class MessageClearHistory implements IMessage {

    private String biome;

    public MessageClearHistory() {
    }

    public MessageClearHistory(String biome) {
        this.biome = biome == null ? "" : biome;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        biome = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, biome);
    }

    public static class Handler implements IMessageHandler<MessageClearHistory, IMessage> {

        @Override
        public IMessage onMessage(MessageClearHistory message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ItemBiomeCompass.clearHistory(player, message.biome);
            return null;
        }

    }

}
