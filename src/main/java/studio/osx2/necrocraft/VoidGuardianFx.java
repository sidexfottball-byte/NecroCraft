package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.relauncher.Side;

/** Original guardian FX. The server sends points in batches; textures never travel over the network. */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class VoidGuardianFx {
    public static final int STYLES=30;
    private static final int MAX_BATCH=512;
    private static final Map<WorldServer,List<Burst>> PENDING=new IdentityHashMap<>();
    private static final SimpleNetworkWrapper CHANNEL=NetworkRegistry.INSTANCE.newSimpleChannel("necro_void_fx");
    private static volatile Consumer<Frame> renderer;
    private static boolean initialized=false;

    private VoidGuardianFx(){}

    static void register(){
        if(initialized)return;
        CHANNEL.registerMessage(Receive.class,Packet.class,0,Side.CLIENT);
        initialized=true;
    }

    /** Called once by the client on atlas setup, never links Minecraft client classes on a dedicated server. */
    public static void renderer(Consumer<Frame> callback){renderer=callback;}

    public static void emit(WorldServer w,int style,double x,double y,double z,int count,double spread){
        if(!initialized || style<0 || style>=STYLES || !Double.isFinite(x) || !Double.isFinite(y)
                || !Double.isFinite(z) || !Double.isFinite(spread) || count<=0)return;
        List<Burst> events=PENDING.computeIfAbsent(w,key->new ArrayList<>());
        if(events.size()<MAX_BATCH)
            events.add(new Burst(style,Math.min(64,count),x,y,z,(float)Math.max(0,Math.min(2,spread))));
    }

    /** Send a small owner-only batch without broadcasting one player's clue. */
    static void sendPlayer(EntityPlayerMP p, List<Burst> points) {
        if (!initialized || points.isEmpty() || points.size() > MAX_BATCH || p.connection == null
                || p.connection.netManager.channel() == null || !p.connection.netManager.isChannelOpen()) return;
        CHANNEL.sendTo(new Packet(p.dimension, points), p);
    }

    @SubscribeEvent public static void tick(TickEvent.WorldTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.world instanceof WorldServer))return;
        WorldServer w=(WorldServer)event.world;
        List<Burst> batch=PENDING.remove(w);
        if(batch==null || batch.isEmpty())return;
        for(EntityPlayer player:w.playerEntities){
            if(!(player instanceof EntityPlayerMP))continue;
            EntityPlayerMP p=(EntityPlayerMP)player;
            if(p.connection==null || p.connection.netManager.channel()==null || !p.connection.netManager.isChannelOpen())continue;
            List<Burst> near=new ArrayList<>();
            for(Burst b:batch){
                double dx=p.posX-b.x,dy=p.posY-b.y,dz=p.posZ-b.z;
                if(dx*dx+dy*dy+dz*dz<=72*72)near.add(b);
            }
            if(!near.isEmpty())CHANNEL.sendTo(new Packet(w.provider.getDimension(),near),p);
        }
    }

    @SubscribeEvent public static void unload(WorldEvent.Unload e){
        if(e.getWorld() instanceof WorldServer)PENDING.remove((WorldServer)e.getWorld());
    }

    public static final class Burst {
        public final int style,count;
        public final double x,y,z;
        public final float spread;
        Burst(int style,int count,double x,double y,double z,float spread){
            this.style=style;this.count=count;this.x=x;this.y=y;this.z=z;this.spread=spread;
        }
    }
    public static final class Packet implements IMessage {
        private List<Burst> items=new ArrayList<>();
        private int dimension;
        public Packet(){}
        Packet(int dimension,List<Burst> items){this.dimension=dimension;this.items=items;}
        public int getDimension(){return dimension;}
        @Override public void toBytes(ByteBuf out){
            out.writeInt(dimension);out.writeShort(items.size());
            for(Burst b:items){
                out.writeByte(b.style);out.writeByte(b.count);
                out.writeDouble(b.x);out.writeDouble(b.y);out.writeDouble(b.z);out.writeFloat(b.spread);
            }
        }
        @Override public void fromBytes(ByteBuf in){
            dimension=in.readInt();
            int size=in.readUnsignedShort();
            if(size>MAX_BATCH || in.readableBytes()!=30*size)return;
            for(int i=0;i<size;i++){
                int style=in.readUnsignedByte(),count=in.readUnsignedByte();
                double x=in.readDouble(),y=in.readDouble(),z=in.readDouble();
                float spread=in.readFloat();
                if(style<STYLES && count>0 && count<=64 && spread>=0 && spread<=2
                    && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z))
                    items.add(new Burst(style,count,x,y,z,spread));
            }
        }
    }

    public static final class Receive implements IMessageHandler<Packet,IMessage>{
        @Override public IMessage onMessage(Packet packet,MessageContext ctx){
            Consumer<Frame> callback=renderer;
            if(callback!=null&&!packet.items.isEmpty())callback.accept(new Frame(packet.getDimension(),packet.items));
            return null;
        }
    }

    /** Keeps the destination dimension bound to the batch while it waits on the render thread. */
    public static final class Frame {
        public final int dimension;
        public final List<Burst> bursts;
        Frame(int dimension,List<Burst> bursts){this.dimension=dimension;this.bursts=bursts;}
    }
}
