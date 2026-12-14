package com.cosmos.retrolootcompass.network;

import com.cosmos.retrolocater.api.BlockPos;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageTargetTest {

    @Test
    void roundTripsTargetAndEmptyTarget() {
        MessageTarget found = new MessageTarget(new BlockPos(-123, 42, 456), true, -1);
        ByteBuf buf = Unpooled.buffer();
        found.toBytes(buf);
        MessageTarget decoded = new MessageTarget();
        decoded.fromBytes(buf);
        assertEquals(new BlockPos(-123, 42, 456), decoded.getPosition());
        assertTrue(decoded.isMinecart());
        assertEquals(-1, decoded.getDimension());

        MessageTarget empty = new MessageTarget(null, false, 0);
        ByteBuf buf2 = Unpooled.buffer();
        empty.toBytes(buf2);
        MessageTarget decoded2 = new MessageTarget();
        decoded2.fromBytes(buf2);
        assertNull(decoded2.getPosition());
        assertFalse(decoded2.isMinecart());
        assertEquals(0, decoded2.getDimension());
    }

}
