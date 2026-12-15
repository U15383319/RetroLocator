package com.cosmos.retrobiomecompass.network;

import com.cosmos.retrobiomecompass.RetroBiomeCompass;
import com.cosmos.retrolocater.api.BiomeStatus;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MessageOpenCompass implements IMessage {

    private static final BiomeStatus[] STATUSES = BiomeStatus.values();

    private List<Entry> entries;
    private boolean canTeleport;
    private boolean historyEnabled;
    private int totalVisited;

    public MessageOpenCompass() {
    }

    public MessageOpenCompass(List<Entry> entries, boolean canTeleport, boolean historyEnabled, int totalVisited) {
        this.entries = entries;
        this.canTeleport = canTeleport;
        this.historyEnabled = historyEnabled;
        this.totalVisited = totalVisited;
    }

    public List<Entry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    public boolean canTeleport() {
        return canTeleport;
    }

    public boolean isHistoryEnabled() {
        return historyEnabled;
    }

    public int getTotalVisited() {
        return totalVisited;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        canTeleport = buf.readBoolean();
        historyEnabled = buf.readBoolean();
        totalVisited = buf.readInt();
        int size = buf.readInt();
        entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            String id = ByteBufUtils.readUTF8String(buf);
            int ord = buf.readByte();
            BiomeStatus status = ord >= 0 && ord < STATUSES.length ? STATUSES[ord] : BiomeStatus.UNCONFIRMED;
            int visited = buf.readInt();
            entries.add(new Entry(id, status, visited));
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(canTeleport);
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
