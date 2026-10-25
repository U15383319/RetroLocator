package com.cosmos.retrostructurecompass.network;

import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Client to server: teleport to the structure the compass in this hand points at. The server checks the
 * permission itself.
 */
public class MessageTeleport implements IMessage {

    private EnumHand hand;

    public MessageTeleport() {
    }

    public MessageTeleport(EnumHand hand) {
        this.hand = hand;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hand = buf.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(hand == EnumHand.OFF_HAND);
    }

    public static class Handler implements IMessageHandler<MessageTeleport, IMessage> {

        @Override
        public IMessage onMessage(MessageTeleport message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> ItemStructureCompass.teleport(player, message.hand));
            return null;
        }

    }

}
