package com.cosmos.retrostructurecompass.network;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrostructurecompass.ReliabilityCodec;
import com.cosmos.retrostructurecompass.RetroStructureCompass;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MessageOpenCompass implements IMessage {

    private static final Reliability[] TIERS = Reliability.values();
    private static final SearchMode[] MODES = SearchMode.values();

    private List<Entry> entries;
    private boolean canChooseMode;
    private boolean canTeleport;
    private boolean historyEnabled;
    private int totalVisited;
    private SearchMode[] serverModes;

    public MessageOpenCompass() {
    }

    public MessageOpenCompass(List<Entry> entries, boolean canChooseMode, boolean canTeleport, boolean historyEnabled, int totalVisited) {
        this.entries = entries;
        this.canChooseMode = canChooseMode;
        this.canTeleport = canTeleport;
        this.historyEnabled = historyEnabled;
        this.totalVisited = totalVisited;
        serverModes = new SearchMode[TIERS.length];
        for (Reliability tier : TIERS) {
            serverModes[tier.ordinal()] = RetroLocaterAPI.searchModeFor(SearchMode.DEFAULT, tier);
        }
    }

    public boolean canChooseMode() {
        return canChooseMode;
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

    public SearchMode searchModeFor(SearchMode mode, Reliability tier) {
        return mode.forTier(tier, serverModes[tier.ordinal()]);
    }

    public List<Entry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        canChooseMode = buf.readBoolean();
        canTeleport = buf.readBoolean();
        historyEnabled = buf.readBoolean();
        totalVisited = buf.readInt();
        serverModes = new SearchMode[TIERS.length];
        for (int i = 0; i < TIERS.length; i++) {
            int mode = buf.readByte();
            serverModes[i] = mode >= 0 && mode < MODES.length ? MODES[mode] : SearchMode.PREDICT;
        }
        int size = buf.readInt();
        entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(new Entry(ByteBufUtils.readUTF8String(buf), buf.readBoolean(), ReliabilityCodec.read(buf), buf.readInt()));
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(canChooseMode);
        buf.writeBoolean(canTeleport);
        buf.writeBoolean(historyEnabled);
        buf.writeInt(totalVisited);
        for (SearchMode mode : serverModes) {
            buf.writeByte(mode.ordinal());
        }
        buf.writeInt(entries.size());
        for (Entry entry : entries) {
            ByteBufUtils.writeUTF8String(buf, entry.getId());
            buf.writeBoolean(entry.canFindUnexplored());
            ReliabilityCodec.write(buf, entry.getReliability());
            buf.writeInt(entry.getVisitedCount());
        }
    }

    public static class Entry {

        private final String id;
        private final boolean unexplored;
        @Nullable
        private final PredictionReliability reliability;
        private final int visitedCount;

        public Entry(String id, boolean unexplored, @Nullable PredictionReliability reliability, int visitedCount) {
            this.id = id;
            this.unexplored = unexplored;
            this.reliability = reliability;
            this.visitedCount = visitedCount;
        }

        public String getId() {
            return id;
        }

        public boolean canFindUnexplored() {
            return unexplored;
        }

        @Nullable
        public PredictionReliability getReliability() {
            return reliability;
        }

        public int getVisitedCount() {
            return visitedCount;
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
