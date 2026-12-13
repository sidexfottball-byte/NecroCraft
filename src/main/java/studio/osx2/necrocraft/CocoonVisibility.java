package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Server-authored boundaries; a client never guesses which dark dungeon it entered. */
public final class CocoonVisibility {
    private static SimpleNetworkWrapper channel;
    private static volatile Region region;

    private CocoonVisibility() {}

    static void network() {
        channel = NetworkRegistry.INSTANCE.newSimpleChannel(NecroCraft.ID + "_cocoon");
        channel.registerMessage(Handler.class, Region.class, 0, Side.CLIENT);
    }

    static void refresh(WorldServer world, LairEntranceData d) {
        SpiderLairLayout.Section room = d.layout.rooms[2];
        BlockPos a = SpiderLairLayout.at(d, room.left, -1, room.start);
        BlockPos b = SpiderLairLayout.at(d, room.right, room.roof, d.layout.gates[2]);
        AxisAlignedBB bounds = new AxisAlignedBB(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()) + 1, b.getY() + 1, Math.max(a.getZ(), b.getZ()) + 1);
        AxisAlignedBB approach = bounds.grow(12);
        for (EntityPlayer p : world.playerEntities) {
            if (!(p instanceof EntityPlayerMP) || p.isCreative() || p.isSpectator() || !approach.contains(p.getPositionVector())) continue;
            EntityPlayerMP player = (EntityPlayerMP) p;
            if (player.connection != null) channel.sendTo(new Region(world.provider.getDimension(), bounds), player);
        }
    }

    /** Creative/spectator keep a clear overview. Survival darkness also hides the minimap. */
    public static boolean inside(Entity entity) {
        Region r = region;
        if (!(entity instanceof EntityPlayer) || r == null || System.nanoTime() >= r.expires) return false;
        EntityPlayer player = (EntityPlayer) entity;
        return player.isEntityAlive() && !player.isSpectator() && !player.isCreative()
                && player.dimension == r.dimension && r.bounds.contains(player.getPositionVector());
    }

    public static boolean torch(Entity entity) {
        if (!(entity instanceof EntityPlayer)) return false;
        EntityPlayer player = (EntityPlayer) entity;
        Item item = Item.getItemFromBlock(Blocks.TORCH);
        return player.getHeldItemMainhand().getItem() == item || player.getHeldItemOffhand().getItem() == item;
    }

    public static void clearClient() { region = null; }

    public static final class Region implements IMessage {
        private int dimension;
        private AxisAlignedBB bounds;
        private long expires;
        public Region() {}
        Region(int dimension, AxisAlignedBB bounds) { this.dimension = dimension; this.bounds = bounds; }
        @Override public void toBytes(ByteBuf b) {
            b.writeInt(dimension);
            b.writeDouble(bounds.minX).writeDouble(bounds.minY).writeDouble(bounds.minZ);
            b.writeDouble(bounds.maxX).writeDouble(bounds.maxY).writeDouble(bounds.maxZ);
        }
        @Override public void fromBytes(ByteBuf b) {
            dimension = b.readInt();
            bounds = new AxisAlignedBB(b.readDouble(), b.readDouble(), b.readDouble(),
                    b.readDouble(), b.readDouble(), b.readDouble());
        }
    }

    public static final class Handler implements IMessageHandler<Region, IMessage> {
        @Override public IMessage onMessage(Region message, MessageContext context) {
            message.expires = System.nanoTime() + 5000000000L;
            region = message;
            return null;
        }
    }
}
