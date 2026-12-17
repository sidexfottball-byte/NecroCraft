package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Client reports deliberate input; the encounter authorizes and validates it on the server. */
public final class WatcherInput {
    public static final int STEP = 1, JUMP = 2, ATTACK = 4, LOOK = 8, INTERACT = 16;
    public static boolean inGateDimension(int dimension) { return dimension == GateSystem.ID; }
    private static final int MASK = STEP | JUMP | ATTACK | LOOK;
    private static SimpleNetworkWrapper channel;

    private WatcherInput() {}

    static void network() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel("necro_watch");
        channel.registerMessage(Receiver.class, Input.class, 0, Side.SERVER);
    }

    private static boolean validFlags(int flags) {
        return flags == INTERACT || (flags != 0 && (flags & ~MASK) == 0);
    }

    public static void send(EntityStoneWatcher boss, int flags) {
        if (channel != null && validFlags(flags))
            channel.sendToServer(new Input(boss.getEntityId(), boss.poseStamp(), flags));
    }

    public static final class Input implements IMessage {
        private int id, stamp, flags;
        public Input() {}
        private Input(int id, int stamp, int flags) {
            this.id = id; this.stamp = stamp; this.flags = flags;
        }
        @Override public void toBytes(ByteBuf b) {
            b.writeInt(id); b.writeInt(stamp); b.writeByte(flags);
        }
        @Override public void fromBytes(ByteBuf b) {
            if (b.readableBytes() != 9) { b.skipBytes(b.readableBytes()); return; }
            id = b.readInt(); stamp = b.readInt(); flags = b.readUnsignedByte();
        }
    }

    public static final class Receiver implements IMessageHandler<Input, IMessage> {
        @Override public IMessage onMessage(Input msg, MessageContext ctx) {
            if (msg.id <= 0 || !validFlags(msg.flags)) return null;
            EntityPlayerMP p = ctx.getServerHandler().player;
            WorldServer w = p.getServerWorld();
            w.addScheduledTask(() -> {
                if (p.world != w || !p.isEntityAlive() || p.isSpectator() || p.isCreative()) return;
                Entity e = w.getEntityByID(msg.id);
                if (!(e instanceof EntityStoneWatcher)) return;
                EntityStoneWatcher boss = (EntityStoneWatcher) e;
                if (!boss.isEntityAlive() || !boss.inArenaFight()
                        || boss.poseStamp() != msg.stamp || !boss.containsPlayer(p)) return;
                if (msg.flags == INTERACT) {
                    if (boss.pose() == EntityStoneWatcher.COUNT) boss.receiveTrialLever(p);
                } else if (boss.pose() == EntityStoneWatcher.WATCH) {
                    boss.receiveInput(p, msg.flags);
                }
            });
            return null;
        }
    }
}
