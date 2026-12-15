package com.cosmos.retrobiomecompass.network;

import com.cosmos.retrobiomecompass.item.ItemBiomeCompass;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Persists the skip-visited toggle on the held Biome Compass as soon as the player clicks it in the GUI.
 */
public class MessageSetOptions implements IMessage {

    private boolean skipVisited;

    public MessageSetOptions() {
    }

    public MessageSetOptions(boolean skipVisited) {
        this.skipVisited = skipVisited;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        skipVisited = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(skipVisited);
    }

    public static class Handler implements IMessageHandler<MessageSetOptions, IMessage> {

        @Override
        public IMessage onMessage(MessageSetOptions message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ItemBiomeCompass.setOptions(player, message.skipVisited);
            return null;
        }

    }

}
