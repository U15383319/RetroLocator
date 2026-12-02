package com.cosmos.retrobiomecompass.network;

import com.cosmos.retrobiomecompass.RetroBiomeCompass;
import com.cosmos.retrolocater.api.BiomeStatus;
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
 * Server to client: the biomes the compass can look for in the player's dimension (by registry name), their status,
 * and visited counts, opens or refreshes the selection screen.
 */
public class MessageOpenCompass implements IMessage {

    private EnumHand hand;
    private List<Entry> entries;
    private boolean historyEnabled;
    private int totalVisited;

    public MessageOpenCompass() {
    }

    public MessageOpenCompass(EnumHand hand, List<Entry> entries, boolean historyEnabled, int totalVisited) {
        this.hand = hand;
        this.entries = entries;
        this.historyEnabled = historyEnabled;
        this.totalVisited = totalVisited;
    }

    public EnumHand getHand() {
        return hand;
    }

    public List<Entry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    public boolean isHistoryEnabled() {
        return historyEnabled;
    }

    public int getTotalVisited() {
        return totalVisited;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        hand = buf.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
        historyEnabled = buf.readBoolean();
        totalVisited = buf.readInt();
        int size = buf.readInt();
        entries = new ArrayList<>(size);
        BiomeStatus[] values = BiomeStatus.values();
        for (int i = 0; i < size; i++) {
            String biome = ByteBufUtils.readUTF8String(buf);
            int status = buf.readByte();
            BiomeStatus biomeStatus = status >= 0 && status < values.length ? values[status] : BiomeStatus.CONFIRMED;
            int visitedCount = buf.readInt();
            entries.add(new Entry(biome, biomeStatus, visitedCount));
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(hand == EnumHand.OFF_HAND);
        buf.writeBoolean(historyEnabled);
        buf.writeInt(totalVisited);
        buf.writeInt(entries.size());
        for (Entry entry : entries) {
            ByteBufUtils.writeUTF8String(buf, entry.getId());
            buf.writeByte(entry.getStatus().ordinal());
            buf.writeInt(entry.getVisitedCount());
        }
    }

    public static class Entry {

        private final String id;
        private final BiomeStatus status;
        private final int visitedCount;

        public Entry(String id, BiomeStatus status, int visitedCount) {
            this.id = id;
            this.status = status;
            this.visitedCount = visitedCount;
        }

        public String getId() {
            return id;
        }

        public BiomeStatus getStatus() {
            return status;
        }

        public int getVisitedCount() {
            return visitedCount;
        }

    }

    public static class Handler implements IMessageHandler<MessageOpenCompass, IMessage> {

        @Override
        public IMessage onMessage(MessageOpenCompass message, MessageContext ctx) {
            RetroBiomeCompass.proxy.openCompassScreen(message);
            return null;
        }

    }

}
