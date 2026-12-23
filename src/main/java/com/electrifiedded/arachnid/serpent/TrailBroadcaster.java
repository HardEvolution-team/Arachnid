package com.electrifiedded.arachnid.serpent;

import com.electrifiedded.arachnid.net.ArachnidNetwork;
import io.netty.buffer.Unpooled;
import java.util.function.Consumer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;

/** Streams the body trail of one snake to the players who see it: deltas, with a full copy now and then. */
final class TrailBroadcaster {
    private final TitanoboaEntity snake;
    private int lastSentSeq = -1;

    TrailBroadcaster(TitanoboaEntity snake) { this.snake = snake; }

    static byte[] bytes(Consumer<PacketBuffer> writer) {
        PacketBuffer b = new PacketBuffer(Unpooled.buffer());
        try {
            writer.accept(b);
            byte[] data = new byte[b.readableBytes()];
            b.readBytes(data);
            return data;
        } finally {
            b.release();
        }
    }

    private byte[] full() { return bytes(b -> snake.trail.writeFull(b, snake.rig.bodyLen + 3.0)); }

    void tick() {
        if (snake.trail.size() < 2) return;
        boolean full = snake.brain.fullSync || lastSentSeq < 0 || snake.ticksExisted % 40 == 0 || snake.trail.newestSeq() - lastSentSeq > 6;
        if (!full && !snake.brain.moved) return;
        byte[] data = full ? full() : bytes(b -> snake.trail.writeDelta(b, lastSentSeq));
        byte kind = (byte) (!full ? 0 : (snake.brain.motion == 2 ? 2 : (snake.brain.motion == 3 ? 3 : 1)));
        ArachnidNetwork.CH.sendToAllTracking(new ArachnidNetwork.SnakePacket(snake.getEntityId(), kind, data), snake);
        snake.brain.fullSync = false;
        lastSentSeq = snake.trail.newestSeq();
    }

    void sendTo(EntityPlayerMP player) {
        if (snake.trail.size() > 1) ArachnidNetwork.CH.sendTo(new ArachnidNetwork.SnakePacket(snake.getEntityId(), (byte) 1, full()), player);
    }
}
