package com.cosmos.retrobiomecompass.network;

import com.cosmos.retrobiomecompass.item.ItemBiomeCompass;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

public class MessageLocate implements IMessage {

    private String biome;
    private boolean skipVisited;
    private boolean teleport;

    public MessageLocate() {
    }

    public MessageLocate(String biome, boolean skipVisited, boolean teleport) {
        this.biome = biome;
        this.skipVisited = skipVisited;
        this.teleport = teleport;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        biome = ByteBufUtils.readUTF8String(buf);
        skipVisited = buf.readBoolean();
        teleport = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, biome);
        buf.writeBoolean(skipVisited);
        buf.writeBoolean(teleport);
    }

    public static class Handler implements IMessageHandler<MessageLocate, IMessage> {

        @Override
        public IMessage onMessage(MessageLocate message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ItemBiomeCompass.locate(player, message.biome, message.skipVisited, message.teleport);
            return null;
        }

    }

}
