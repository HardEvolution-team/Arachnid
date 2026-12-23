package com.electrifiedded.arachnid.net;

import com.electrifiedded.arachnid.ArachnidMod;
import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Titanoboa body stream (full or delta trail), server -> client. */
public final class ArachnidNetwork {
    public static final SimpleNetworkWrapper CH = NetworkRegistry.INSTANCE.newSimpleChannel(ArachnidMod.MODID);

    private ArachnidNetwork() {}

    public static void init() {
        CH.registerMessage(SnakeHandler.class, SnakePacket.class, 0, Side.CLIENT);
        CH.registerMessage(LimbHandler.class, LimbPacket.class, 1, Side.CLIENT);
    }

    public static final class SnakePacket implements IMessage {
        public int id;
        public byte kind;
        public byte[] data;

        public SnakePacket() {}

        public SnakePacket(int id, byte kind, byte[] data) {
            this.id = id;
            this.kind = kind;
            this.data = data;
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeInt(id);
            b.writeByte(kind);
            b.writeInt(data.length);
            b.writeBytes(data);
        }

        @Override
        public void fromBytes(ByteBuf b) {
            id = b.readInt();
            kind = b.readByte();
            data = new byte[b.readInt()];
            b.readBytes(data);
        }
    }

    public static final class SnakeHandler implements IMessageHandler<SnakePacket, IMessage> {
        @Override
        public IMessage onMessage(SnakePacket m, MessageContext ctx) {
            ArachnidMod.proxy.snakePacket(m.id, m.kind, m.data);
            return null;
        }
    }

    /** lost-limb mask of a player */
    public static final class LimbPacket implements IMessage {
        public long most, least;
        public int mask;

        public LimbPacket() {}

        public LimbPacket(java.util.UUID id, int mask) {
            most = id.getMostSignificantBits();
            least = id.getLeastSignificantBits();
            this.mask = mask;
        }

        @Override
        public void toBytes(ByteBuf b) { b.writeLong(most); b.writeLong(least); b.writeByte(mask); }

        @Override
        public void fromBytes(ByteBuf b) { most = b.readLong(); least = b.readLong(); mask = b.readByte(); }
    }

    public static final class LimbHandler implements IMessageHandler<LimbPacket, IMessage> {
        @Override
        public IMessage onMessage(LimbPacket m, MessageContext ctx) {
            com.electrifiedded.arachnid.limbs.ClientLimbs.set(new java.util.UUID(m.most, m.least), m.mask);
            return null;
        }
    }
}
