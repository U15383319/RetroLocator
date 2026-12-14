package com.cosmos.retrolootcompass.network;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolootcompass.RetroLootCompass;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

import javax.annotation.Nullable;

public class MessageTarget implements IMessage {

    @Nullable
    private BlockPos position;
    private boolean minecart;
    private int dimension;

    public MessageTarget() {
    }

    public MessageTarget(@Nullable BlockPos position, boolean minecart, int dimension) {
        this.position = position;
        this.minecart = minecart;
        this.dimension = dimension;
    }

    @Nullable
    public BlockPos getPosition() {
        return position;
    }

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
