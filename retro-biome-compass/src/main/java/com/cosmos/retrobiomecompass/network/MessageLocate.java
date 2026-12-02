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
 * Client to server: the biome the player picked for the compass in their hand.
 */
public class MessageLocate implements IMessage {

    /**
     * Longer strings are not biome registry names, don't search for them
     */
    private static final int MAX_ID_LENGTH = 256;

    private EnumHand hand;
    private String biome;
    private boolean skipVisited;
    private boolean teleport;

    public MessageLocate() {
    }

    /**
     * @param skipVisited whether to skip biome patches the player already visited or actively skipped
     * @param teleport    then teleport there, for the teleport button with a biome selected
     */
    public MessageLocate(EnumHand hand, String biome, boolean skipVisited, boolean teleport) {
        this.hand = hand;
        this.biome = biome;
        this.skipVisited = skipVisited;
        this.teleport = teleport;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hand = buf.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
        biome = ByteBufUtils.readUTF8String(buf);
        skipVisited = buf.readBoolean();
        teleport = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(hand == EnumHand.OFF_HAND);
        ByteBufUtils.writeUTF8String(buf, biome);
        buf.writeBoolean(skipVisited);
        buf.writeBoolean(teleport);
    }

    public static class Handler implements IMessageHandler<MessageLocate, IMessage> {

        @Override
        public IMessage onMessage(MessageLocate message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            if (message.biome.isEmpty() || message.biome.length() > MAX_ID_LENGTH) {
                return null;
            }
            // Network thread: the search reads the world, run it on the server thread
            player.getServerWorld().addScheduledTask(() -> ItemBiomeCompass.locate(player, message.hand, message.biome, message.skipVisited, message.teleport));
            return null;
        }

    }

}
