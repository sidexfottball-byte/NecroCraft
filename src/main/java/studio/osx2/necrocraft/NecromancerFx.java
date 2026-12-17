package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Sends a single small geometry cue, never one packet per visual fragment. */
public final class NecromancerFx {
    public static final int AURA = 0, CAST_MARK = 1, CAST_BURST = 2, SHOCKWAVE = 3, SLASH = 4,
            BEAM_CHARGE = 5, BEAM_FIRE = 6, BLINK_OUT = 7, BLINK_IN = 8, SPIN = 9, SUMMON = 10,
            RITUAL = 11, STUN = 12, ROAR = 13, FLIGHT = 14, STEP = 15, BOLT_MARK = 16,
            BOLT_HIT = 17, ECHO = 18, ECHO_TRAIL = 19, ECHO_BURST = 20, LAND = 21, DEATH = 22,
            WARD = 23, DESCENT = 24, CAST_CHARGE = 25, CROWN_RIFT_TELL = 26, CROWN_RIFT_HIT = 27,
            CROWN_DASH_TELL = 28, CROWN_DASH_HIT = 29, CROWN_SEAL_TELL = 30, CROWN_SEAL_HIT = 31,
            CROWN_SAFE = 32, CROWN_ORBS = 33, CROWN_LAMP_TELL = 34, CROWN_LAMP_RISE = 35, CROWN_LAMP_FALL = 36;
    private static SimpleNetworkWrapper channel;

    private NecromancerFx() {}

    static void network() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel("necrocraft_fx");
        channel.registerMessage(ClientReceiver.class, Cue.class, 0, Side.CLIENT);
    }

    /** Yaw is Minecraft's rotationYaw (zero points south). Size is an override for radius/length in blocks. */
    public static void emit(World world, int kind, double x, double y, double z, float yaw, float size) {
        emit(world, kind, x, y, z, yaw, size, 0);
    }

    /** Explicit lifetime for such cues as the ordered floor seals; zero uses kind defaults. */
    public static void emit(World world, int kind, double x, double y, double z, float yaw, float size, int lifetime) {
        send(world, kind, x, y, z, yaw, size, lifetime, 0, Long.MIN_VALUE);
    }

    /** Correlate intermittent samples of the same echo without guessing which nearby player owns it. */
    public static void emitTracked(World world, int kind, double x, double y, double z, float yaw, float size, int trackId) {
        if (world != null) emitTracked(world, kind, x, y, z, yaw, size, trackId, world.getTotalWorldTime());
    }

    public static void emitTracked(World world, int kind, double x, double y, double z, float yaw, float size, int trackId, long sampleTick) {
        send(world, kind, x, y, z, yaw, size, 0, trackId, sampleTick);
    }

    private static void send(World world, int kind, double x, double y, double z, float yaw, float size, int lifetime, int trackId, long sampleTick) {
        if (world == null || !valid(kind, x, y, z, yaw, size, lifetime)) return;
        int dimension = world.provider.getDimension();
        if (world.isRemote) {
            studio.osx2.necrocraft.client.NecromancerFxClient.local(world, kind, x, y, z, yaw, size, lifetime);
        } else if (channel != null) {
            channel.sendToAllAround(new Cue(dimension, kind, x, y, z, yaw, size, lifetime, trackId, sampleTick),
                    new NetworkRegistry.TargetPoint(dimension, x, y, z, 64));
        }
    }

    private static boolean valid(int kind, double x, double y, double z, float yaw, float size, int lifetime) {
        return kind >= AURA && kind <= CROWN_LAMP_FALL && lifetime >= 0 && lifetime <= 80 && Double.isFinite(x) && Double.isFinite(y)
                && Double.isFinite(z) && Float.isFinite(yaw) && Float.isFinite(size) && size > 0 && size <= 48;
    }

    public static final class Cue implements IMessage {
        private int dimension, kind, lifetime, trackId;
        private long sourceTick = Long.MIN_VALUE;
        private double x, y, z;
        private float yaw, size;

        public Cue() {}
        private Cue(int dimension, int kind, double x, double y, double z, float yaw, float size, int lifetime, int trackId, long sourceTick) {
            this.trackId = trackId; this.sourceTick = sourceTick;
            this.lifetime = lifetime; this.dimension = dimension; this.kind = kind;
            this.x = x; this.y = y; this.z = z; this.yaw = yaw; this.size = size;
        }
        @Override public void toBytes(ByteBuf out) {
            out.writeInt(dimension); out.writeByte(kind); out.writeByte(lifetime);
            out.writeDouble(x); out.writeDouble(y); out.writeDouble(z);
            out.writeFloat(yaw); out.writeFloat(size);
            if (trackId != 0) { out.writeInt(trackId); out.writeLong(sourceTick); }
        }
        @Override public void fromBytes(ByteBuf in) {
            dimension = in.readInt(); kind = in.readUnsignedByte(); lifetime = in.readUnsignedByte();
            x = in.readDouble(); y = in.readDouble(); z = in.readDouble();
            yaw = in.readFloat(); size = in.readFloat();
            trackId = in.readableBytes() >= 4 ? in.readInt() : 0;
            sourceTick = trackId != 0 && in.readableBytes() >= 8 ? in.readLong() : Long.MIN_VALUE;
        }
    }

    public static final class ClientReceiver implements IMessageHandler<Cue, IMessage> {
        @Override public IMessage onMessage(Cue cue, MessageContext ctx) {
            if (valid(cue.kind, cue.x, cue.y, cue.z, cue.yaw, cue.size, cue.lifetime))
                studio.osx2.necrocraft.client.NecromancerFxClient.receive(ctx.netHandler, cue.dimension, cue.kind,
                        cue.x, cue.y, cue.z, cue.yaw, cue.size, cue.lifetime, cue.trackId, cue.sourceTick);
            return null;
        }
    }
}
