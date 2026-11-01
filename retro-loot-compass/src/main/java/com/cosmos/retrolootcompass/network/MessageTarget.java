package com.cosmos.retrolootcompass.network;

import com.cosmos.retrolootcompass.RetroLootCompass;
import io.netty.buffer.ByteBuf;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import javax.annotation.Nullable;

/**
 * Server to client: what a player's loot compasses point at now
 */
public class MessageTarget implements IMessage {

    @Nullable
    private BlockPos position;
    private boolean minecart;
    private int dimension;

    public MessageTarget() {
    }

    /**
     * @param position null when there is nothing unopened in range
     */
    public MessageTarget(@Nullable BlockPos position, boolean minecart, int dimension) {
        this.position = position;
        this.minecart = minecart;
        this.dimension = dimension;
    }

    @Nullable
    public BlockPos getPosition() {
        return position;
    }

    /**
     * The loot is in a chest minecart, not a block
     */
    public boolean isMinecart() {
        return minecart;
    }

    public int getDimension() {
        return dimension;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        position = buf.readBoolean() ? BlockPos.fromLong(buf.readLong()) : null;
        minecart = buf.readBoolean();
        dimension = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(position != null);
        if (position != null) {
            buf.writeLong(position.toLong());
        }
        buf.writeBoolean(minecart);
        buf.writeInt(dimension);
    }

    public static class Handler implements IMessageHandler<MessageTarget, IMessage> {

        @Override
        public IMessage onMessage(MessageTarget message, MessageContext ctx) {
            RetroLootCompass.proxy.setTarget(message);
            return null;
        }

    }

}
