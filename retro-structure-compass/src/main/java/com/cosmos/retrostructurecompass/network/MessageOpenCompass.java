package com.cosmos.retrostructurecompass.network;

import com.cosmos.retrostructurecompass.RetroStructureCompass;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Server to client: the structures that can be located in the player's dimension, opens the selection screen.
 * Only the server knows them, they include what was recorded in the save.
 */
public class MessageOpenCompass implements IMessage {

    private EnumHand hand;
    private List<Entry> entries;

    public MessageOpenCompass() {
    }

    public MessageOpenCompass(EnumHand hand, List<Entry> entries) {
        this.hand = hand;
        this.entries = entries;
    }

    public EnumHand getHand() {
        return hand;
    }

    public List<Entry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hand = buf.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
        int size = buf.readInt();
        entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(new Entry(ByteBufUtils.readUTF8String(buf), buf.readBoolean()));
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(hand == EnumHand.OFF_HAND);
        buf.writeInt(entries.size());
        for (Entry entry : entries) {
            ByteBufUtils.writeUTF8String(buf, entry.getId());
            buf.writeBoolean(entry.canFindUnexplored());
        }
    }

    public static class Entry {

        private final String id;
        private final boolean unexplored;

        public Entry(String id, boolean unexplored) {
            this.id = id;
            this.unexplored = unexplored;
        }

        public String getId() {
            return id;
        }

        /**
         * Whether it can be found in chunks that were never generated, see StructureEntry#canFindUnexplored
         */
        public boolean canFindUnexplored() {
            return unexplored;
        }

    }

    public static class Handler implements IMessageHandler<MessageOpenCompass, IMessage> {

        @Override
        public IMessage onMessage(MessageOpenCompass message, MessageContext ctx) {
            RetroStructureCompass.proxy.openCompassScreen(message);
            return null;
        }

    }

}
