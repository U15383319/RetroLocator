package com.cosmos.retrobiomecompass.network;

import com.cosmos.retrobiomecompass.item.ItemBiomeCompass;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

public class MessageTeleport implements IMessage {

    public MessageTeleport() {
    }

    @Override
    public void fromBytes(ByteBuf buf) {
    }

    @Override
    public void toBytes(ByteBuf buf) {
    }

    public static class Handler implements IMessageHandler<MessageTeleport, IMessage> {

        @Override
        public IMessage onMessage(MessageTeleport message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            ItemBiomeCompass.teleport(player);
            return null;
        }

    }

}
