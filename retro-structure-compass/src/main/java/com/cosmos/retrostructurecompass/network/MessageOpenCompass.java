package com.cosmos.retrostructurecompass.network;

import com.cosmos.retrolocater.api.PredictionReliability;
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

    private EnumHand hand;
    private List<Entry> entries;
    private boolean canChooseMode;

    public MessageOpenCompass() {
    }

    public MessageOpenCompass(EnumHand hand, List<Entry> entries, boolean canChooseMode) {
        this.hand = hand;
        this.entries = entries;
        this.canChooseMode = canChooseMode;
    }

    /**
     * Whether the server lets this player choose how searches treat predictions
     */
    public boolean canChooseMode() {
        return canChooseMode;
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
        int size = buf.readInt();
        entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            entries.add(new Entry(ByteBufUtils.readUTF8String(buf), buf.readBoolean(), buf.readBoolean(), ReliabilityCodec.read(buf)));
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(hand == EnumHand.OFF_HAND);
        buf.writeBoolean(canChooseMode);
        buf.writeInt(entries.size());
        for (Entry entry : entries) {
            ByteBufUtils.writeUTF8String(buf, entry.getId());
            buf.writeBoolean(entry.canFindUnexplored());
            buf.writeBoolean(entry.canFindUnexploredWhenConfirmingAll());
            ReliabilityCodec.write(buf, entry.getReliability());
        }
    }

    public static class Entry {

        private final String id;
        private final boolean unexplored;
        private final boolean unexploredWhenConfirmingAll;
        @Nullable
        private final PredictionReliability reliability;

        public Entry(String id, boolean unexplored, @Nullable PredictionReliability reliability) {
            this(id, unexplored, false, reliability);
        }

        public Entry(String id, boolean unexplored, boolean unexploredWhenConfirmingAll, @Nullable PredictionReliability reliability) {
            this.id = id;
            this.unexplored = unexplored;
            this.unexploredWhenConfirmingAll = unexploredWhenConfirmingAll;
            this.reliability = reliability;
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

        /**
         * Whether searches that confirm all can find it in chunks that were never generated, see
         * StructureEntry#canFindUnexploredWhenConfirmingAll
         */
        public boolean canFindUnexploredWhenConfirmingAll() {
            return unexploredWhenConfirmingAll;
        }

        /**
         * For structures Retro Locater predicts through its compat, how far the predictions can be trusted
         */
        @Nullable
        public PredictionReliability getReliability() {
            return reliability;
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
