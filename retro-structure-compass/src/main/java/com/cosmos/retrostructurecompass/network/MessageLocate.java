package com.cosmos.retrostructurecompass.network;

import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrostructurecompass.item.CompassSearchMode;
import com.cosmos.retrostructurecompass.item.ItemStructureCompass;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Client to server: the structure the player picked for the compass in their hand.
 */
public class MessageLocate implements IMessage {

    private EnumHand hand;
    private String structure;
    private SearchMode mode;
    private boolean skipVisited;
    private boolean teleport;

    public MessageLocate() {
    }

    /**
     * @param skipVisited whether to skip structures the player already visited or actively skipped
     * @param teleport    then teleport there, for the teleport button with a structure selected
     */
    public MessageLocate(EnumHand hand, String structure, SearchMode mode, boolean skipVisited, boolean teleport) {
        this.hand = hand;
        this.structure = structure;
        this.mode = mode;
        this.skipVisited = skipVisited;
        this.teleport = teleport;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hand = buf.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
        structure = ByteBufUtils.readUTF8String(buf);
        mode = CompassSearchMode.of(buf.readByte());
        skipVisited = buf.readBoolean();
        teleport = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(hand == EnumHand.OFF_HAND);
        ByteBufUtils.writeUTF8String(buf, structure);
        buf.writeByte(mode.ordinal());
        buf.writeBoolean(skipVisited);
        buf.writeBoolean(teleport);
    }

    public static class Handler implements IMessageHandler<MessageLocate, IMessage> {

        @Override
        public IMessage onMessage(MessageLocate message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            // Network thread: the search touches the world, run it on the server thread
            player.getServerWorld().addScheduledTask(() -> ItemStructureCompass.locate(player, message.hand, message.structure, message.mode,
                    message.skipVisited, message.teleport));
            return null;
        }

    }

}
