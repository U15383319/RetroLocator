package com.cosmos.retrostructurecompass.network;

import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrostructurecompass.item.CompassSearchMode;
import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Persists search mode and skip-visited toggles on the held Structure Compass as soon as the player clicks them in the GUI.
 */
public class MessageSetOptions implements IMessage {

    private SearchMode mode;
    private boolean skipVisited;

    public MessageSetOptions() {
    }

    public MessageSetOptions(SearchMode mode, boolean skipVisited) {
        this.mode = mode;
        this.skipVisited = skipVisited;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        mode = CompassSearchMode.of(buf.readByte());
        skipVisited = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(mode.ordinal());
        buf.writeBoolean(skipVisited);
    }

    public static class Handler implements IMessageHandler<MessageSetOptions, IMessage> {

        @Override
        public IMessage onMessage(MessageSetOptions message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ItemStructureCompass.setOptions(player, message.mode, message.skipVisited);
            return null;
        }

    }

}
