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

public final class RailAspInput {
    public static final int TAP=0, HOLD=1, LEFT=2, RIGHT=3, RESCUE=4;
    private static SimpleNetworkWrapper channel;
    private RailAspInput(){}
    static void register(){
        channel=NetworkRegistry.INSTANCE.newSimpleChannel("necro_asp");
        channel.registerMessage(ServerHandler.class,Key.class,0,Side.SERVER);
        channel.registerMessage(ClientHandler.class,Hud.class,1,Side.CLIENT);
    }
    public static void press(int entity,int stamp,long token,int kind){
        if(channel!=null)channel.sendToServer(new Key(entity,stamp,token,kind));
    }
    static void hud(EntityPlayerMP p,long token,int entity,int mode,int count,int target,int duration,int remaining){
        if(channel!=null)channel.sendTo(new Hud(token,entity,mode,count,target,duration,remaining),p);
    }
    public static final class Key implements IMessage {
        private int entity=-1,stamp,kind=-1;
        private long token;
        public Key(){}
        Key(int entity,int stamp,long token,int kind){this.entity=entity;this.stamp=stamp;this.token=token;this.kind=kind;}
        @Override public void toBytes(ByteBuf b){b.writeInt(entity).writeInt(stamp).writeLong(token).writeByte(kind);}
        @Override public void fromBytes(ByteBuf b){
            if(b.readableBytes()!=17){b.skipBytes(b.readableBytes());return;}
            entity=b.readInt();stamp=b.readInt();token=b.readLong();kind=b.readUnsignedByte();
        }
    }
    public static final class ServerHandler implements IMessageHandler<Key,IMessage>{
        @Override public IMessage onMessage(Key key,MessageContext ctx){
            if(key.entity<0 || key.kind<TAP || key.kind>RESCUE)return null;
            EntityPlayerMP p=ctx.getServerHandler().player;
            WorldServer w=p.getServerWorld();
            w.addScheduledTask(()->{
                if(p.world!=w || !p.isEntityAlive() || p.isCreative() || p.isSpectator())return;
                Entity e=w.getEntityByID(key.entity);
                if(!(e instanceof EntityRailAsp))return;
                EntityRailAsp asp=(EntityRailAsp)e;
                if(!asp.giant() || !asp.isEntityAlive())return;
                if(key.kind<=HOLD){RailAspGrip.input(p,asp,key.token,key.kind==HOLD);return;}
                if(asp.poseStamp()!=key.stamp)return;
                if(key.kind==RESCUE)asp.fight.rescue(p);
                else asp.fight.eyeStrike(p,key.kind==LEFT?-1:1);
            });
            return null;
        }
    }

    public static final class Hud implements IMessage {
        public long token;
        public int entity,mode,count,target,duration,remaining;
        public Hud(){}
        Hud(long token,int entity,int mode,int count,int target,int duration,int remaining){
            this.token=token;this.entity=entity;this.mode=mode;this.count=count;this.target=target;
            this.duration=duration;this.remaining=remaining;
        }
        @Override public void toBytes(ByteBuf b){
            b.writeLong(token).writeInt(entity).writeByte(mode).writeByte(count).writeByte(target).writeByte(duration).writeByte(remaining);
        }
        @Override public void fromBytes(ByteBuf b){
            if(b.readableBytes()!=17){b.skipBytes(b.readableBytes());return;}
            token=b.readLong();entity=b.readInt();mode=b.readUnsignedByte();count=b.readUnsignedByte();
            target=b.readUnsignedByte();duration=b.readUnsignedByte();remaining=b.readUnsignedByte();
        }
    }
    public static final class ClientHandler implements IMessageHandler<Hud,IMessage>{
        @Override public IMessage onMessage(Hud msg,MessageContext ctx){
            if(msg.token<=0 || msg.entity<0 || msg.mode>3 || msg.target>14 || msg.duration>100
                    || msg.remaining>msg.duration || msg.count>msg.target)return null;
            studio.osx2.necrocraft.client.RailAspQteClient.enqueue(msg);
            return null;
        }
    }
}
