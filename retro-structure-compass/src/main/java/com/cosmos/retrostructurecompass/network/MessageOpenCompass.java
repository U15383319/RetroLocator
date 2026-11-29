package com.cosmos.retrostructurecompass.network;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrostructurecompass.ReliabilityCodec;
import com.cosmos.retrostructurecompass.RetroStructureCompass;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.EnumHand;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Server to client: the structures that can be located in the player's dimension, opens the selection screen.
 * Only the server knows them, they include what was recorded in the save.
 */
public class MessageOpenCompass implements IMessage {

    private static final Reliability[] TIERS = Reliability.values();
    private static final SearchMode[] MODES = SearchMode.values();

    private EnumHand hand;
    private List<Entry> entries;
    private boolean canChooseMode;
    private boolean historyEnabled;
    private int totalVisited;
    /**
     * What the server's own setting does with each tier, by its ordinal
     */
    private SearchMode[] serverModes;

    public MessageOpenCompass() {
    }

    public MessageOpenCompass(EnumHand hand, List<Entry> entries, boolean canChooseMode, boolean historyEnabled, int totalVisited) {
        this.hand = hand;
        this.entries = entries;
        this.canChooseMode = canChooseMode;
        this.historyEnabled = historyEnabled;
        this.totalVisited = totalVisited;
        serverModes = new SearchMode[TIERS.length];
        for (Reliability tier : TIERS) {
            serverModes[tier.ordinal()] = RetroLocaterAPI.searchModeFor(SearchMode.DEFAULT, tier);
        }
    }

    /**
     * Whether the server lets this player choose how searches treat predictions
     */
    public boolean canChooseMode() {
        return canChooseMode;
    }

    /**
     * Whether the server tracks visited/skipped structures for the "next structure" feature
     */
    public boolean isHistoryEnabled() {
        return historyEnabled;
    }

    /**
     * Total number of remembered structure positions for this player in the current dimension
     */
    public int getTotalVisited() {
        return totalVisited;
    }

    /**
     * What a search in this mode does with structures of a tier (PREDICT, CONFIRM or GENERATED), as the server is
     * set up
     */
    public SearchMode searchModeFor(SearchMode mode, Reliability tier) {
        return mode.forTier(tier, serverModes[tier.ordinal()]);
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
        canChooseMode = buf.readBoolean();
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
        buf.writeBoolean(hand == EnumHand.OFF_HAND);
        buf.writeBoolean(canChooseMode);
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

        /**
         * Whether it is computed from the seed, so it can be found in chunks that were never generated where the
         * search's mode allows its tier, see StructureEntry#canFindUnexplored
         */
        public boolean canFindUnexplored() {
            return unexplored;
        }

        /**
         * For structures computed from the seed, how far their positions can be trusted (exact for vanilla's)
         */
        @Nullable
        public PredictionReliability getReliability() {
            return reliability;
        }

        /**
         * How many instances of this structure the player has visited or actively skipped in this dimension
         */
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
