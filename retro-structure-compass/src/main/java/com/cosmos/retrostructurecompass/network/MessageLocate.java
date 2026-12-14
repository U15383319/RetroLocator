package com.cosmos.retrostructurecompass.network;

import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrostructurecompass.item.CompassSearchMode;
import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

public class MessageLocate implements IMessage {

    private String structure;
    private SearchMode mode;
    private boolean skipVisited;
    private boolean teleport;

    public MessageLocate() {
    }

    public MessageLocate(String structure, SearchMode mode, boolean skipVisited, boolean teleport) {
        this.structure = structure;
        this.mode = mode;
        this.skipVisited = skipVisited;
        this.teleport = teleport;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        structure = ByteBufUtils.readUTF8String(buf);
        mode = CompassSearchMode.of(buf.readByte());
        skipVisited = buf.readBoolean();
        teleport = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, structure);
        buf.writeByte(mode.ordinal());
        buf.writeBoolean(skipVisited);
        buf.writeBoolean(teleport);
    }

    public static class Handler implements IMessageHandler<MessageLocate, IMessage> {

        @Override
        public IMessage onMessage(MessageLocate message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ItemStructureCompass.locate(player, message.structure, message.mode, message.skipVisited, message.teleport);
            return null;
        }

    }

}
