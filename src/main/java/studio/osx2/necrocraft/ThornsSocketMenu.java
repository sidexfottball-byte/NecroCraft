package studio.osx2.necrocraft;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.client.ThornsSocketScreen;

public final class ThornsSocketMenu {
    private static final SimpleNetworkWrapper NET=NetworkRegistry.INSTANCE.newSimpleChannel("necro_thorns_socket");
    private static final Map<EntityPlayerMP,Session> LIVE=new WeakHashMap<>();
    static final String KEY="necrocraft.thorns_socket.";
    public static final int INSERT=0, EXTRACT=1, CANCEL=2;
    public static final int OPEN=0, INSTALLED=1, EXTRACTED=2, NO_INSERT=3, NO_SPACE=4, CLOSED=5;
    private static final long WINDOW=1200L;
    private static boolean registered;
    private ThornsSocketMenu(){}
    static void register(){
        if(registered)return;
        NET.registerMessage(IntentHandler.class,Intent.class,0,Side.SERVER);
        NET.registerMessage(ViewHandler.class,View.class,1,Side.CLIENT);
        registered=true;
    }
    private static final class Session {
        final WorldServer world;
        final BlockPos table;
        final int slot;
        long nonce,until;
        ItemStack preview;
        Session(WorldServer world,BlockPos table,int slot){
            this.world=world;this.table=table.toImmutable();this.slot=slot;
        }
        void renew(EntityPlayerMP p){
            long next;
            do next=ThreadLocalRandom.current().nextLong();while(next==0L||next==nonce);
            nonce=next;until=world.getTotalWorldTime()+WINDOW;
            preview=p.getHeldItemMainhand().copy();
        }
    }
    private static boolean near(EntityPlayerMP p,WorldServer world,BlockPos pos){
        if(p.world!=world||!p.isEntityAlive()||p.isSpectator()||!world.isBlockLoaded(pos)
                ||world.getBlockState(pos).getBlock()!=FrostSocketTable.BLOCK)return false;
        Vec3d point=new Vec3d(pos.getX()+.5,pos.getY()+.52,pos.getZ()+.5);
        if(p.getDistanceSq(point.x,point.y,point.z)>36)return false;
        net.minecraft.util.math.RayTraceResult ray=world.rayTraceBlocks(p.getPositionEyes(1),point,false,true,false);
        return ray==null||pos.equals(ray.getBlockPos());
    }
    static void open(EntityPlayerMP p,BlockPos table){
        if(!registered||p.openContainer!=p.inventoryContainer||!near(p,p.getServerWorld(),table))return;
        if(!ThornsSocketStorage.isThorns(p.getHeldItemMainhand())){
            p.sendStatusMessage(new TextComponentTranslation(KEY+"hold"),true);
            return;
        }
        Session s=new Session(p.getServerWorld(),table,p.inventory.currentItem);
        s.renew(p);LIVE.put(p,s);
        send(p,s,OPEN,0);
    }
    /** Switching sockets revokes the previous Thorns session and its nonce. */
    static void cancelFor(EntityPlayerMP p){
        Session s=LIVE.remove(p);
        if(s!=null)send(p,s,CLOSED,s.nonce);
    }
    public static void choose(long nonce,int operation){
        if(registered&&nonce!=0&&operation>=INSERT&&operation<=CANCEL)NET.sendToServer(new Intent(nonce,operation));
    }
    private static void send(EntityPlayerMP p,Session s,int result,long previous){
        if(result==CLOSED){NET.sendTo(new View(result,p.dimension,previous,0,false,0),p);return;}
        NET.sendTo(new View(result,p.dimension,previous,s.nonce,ThornsSocketStorage.installed(s.preview),supplies(p.inventory)),p);
    }
    private static void handle(EntityPlayerMP p,Intent in){
        Session s=LIVE.get(p);
        if(s==null||s.nonce!=in.nonce)return;
        if(in.operation==CANCEL){LIVE.remove(p);return;}
        ItemStack now=p.getHeldItemMainhand();
        long tick=s.world.getTotalWorldTime();
        if(tick>=s.until||tick<s.until-WINDOW||p.inventory.currentItem!=s.slot||p.openContainer!=p.inventoryContainer
                ||!near(p,s.world,s.table)||!ThornsSocketStorage.isThorns(now)||!ItemStack.areItemStacksEqual(s.preview,now)){
            LIVE.remove(p);send(p,s,CLOSED,in.nonce);return;
        }
        if(ThornsSocketStorage.installed(now)!=(in.operation==EXTRACT)){
            LIVE.remove(p);send(p,s,CLOSED,in.nonce);return;
        }
        int result=exchange(p.inventory,now,in.operation);
        s.renew(p);
        if(result==INSTALLED||result==EXTRACTED)p.inventoryContainer.detectAndSendChanges();
        send(p,s,result,in.nonce);
    }
    private static boolean material(ItemStack s){return s.getItem()==FrostSocketTable.THORNS_INSERT&&!s.hasTagCompound();}
    static int supplies(InventoryPlayer p){
        int n=material(p.offHandInventory.get(0))?p.offHandInventory.get(0).getCount():0;
        for(ItemStack s:p.mainInventory)if(material(s))n+=s.getCount();
        return n;
    }
    /** Both input and output have been planned before any irreversible inventory mutation. */
    static int exchange(InventoryPlayer bag,ItemStack rune,int op){
        if(!ThornsSocketStorage.isThorns(rune))return CLOSED;
        if(op==INSERT&&!ThornsSocketStorage.installed(rune)){
            ItemStack material=ItemStack.EMPTY;
            for(ItemStack s:bag.mainInventory)if(material(s)){material=s;break;}
            if(material.isEmpty()&&material(bag.offHandInventory.get(0)))material=bag.offHandInventory.get(0);
            if(material.isEmpty())return NO_INSERT;
            material.shrink(1);
            ThornsSocketStorage.setInstalled(rune,true);
            bag.markDirty();return INSTALLED;
        }
        if(op==EXTRACT&&ThornsSocketStorage.installed(rune)){
            int dest=-1,empty=-1;
            for(int slot=0;slot<bag.mainInventory.size();slot++){
                ItemStack s=bag.mainInventory.get(slot);
                if(s.isEmpty()){if(empty<0)empty=slot;continue;}
                if(material(s)&&s.getCount()<Math.min(bag.getInventoryStackLimit(),s.getMaxStackSize())){
                    dest=slot;break;
                }
            }
            if(dest<0)dest=empty;
            if(dest<0)return NO_SPACE;
            ItemStack at=bag.mainInventory.get(dest);
            if(at.isEmpty())bag.mainInventory.set(dest,new ItemStack(FrostSocketTable.THORNS_INSERT));
            else at.grow(1);
            ThornsSocketStorage.setInstalled(rune,false);
            bag.markDirty();return EXTRACTED;
        }
        return CLOSED;
    }
    public static final class Intent implements IMessage{
        long nonce;int operation=-1;
        public Intent(){}
        Intent(long nonce,int operation){this.nonce=nonce;this.operation=operation;}
        @Override public void fromBytes(ByteBuf b){
            operation=-1;
            if(b.readableBytes()!=9){b.skipBytes(b.readableBytes());return;}
            nonce=b.readLong();operation=b.readUnsignedByte();
        }
        @Override public void toBytes(ByteBuf b){b.writeLong(nonce).writeByte(operation);}
        boolean valid(){return nonce!=0L&&operation>=INSERT&&operation<=CANCEL;}
    }
    public static final class IntentHandler implements IMessageHandler<Intent,IMessage>{
        @Override public IMessage onMessage(Intent in,MessageContext context){
            if(context.side!=Side.SERVER||!in.valid())return null;
            NetHandlerPlayServer h=context.getServerHandler();
            EntityPlayerMP p=h.player;
            if(p!=null)p.getServerWorld().addScheduledTask(()->{
                if(p.connection==h&&h.netManager.isChannelOpen())handle(p,in);
            });
            return null;
        }
    }
    public static final class View implements IMessage{
        int code=-1,dimension,stock;
        long before,after;
        boolean installed;
        public View(){}
        View(int code,int dimension,long before,long after,boolean installed,int stock){
            this.code=code;this.dimension=dimension;this.before=before;this.after=after;this.installed=installed;this.stock=stock;
        }
        @Override public void fromBytes(ByteBuf b){
            code=-1;
            if(b.readableBytes()!=26){b.skipBytes(b.readableBytes());return;}
            code=b.readUnsignedByte();dimension=b.readInt();before=b.readLong();after=b.readLong();
            installed=b.readBoolean();stock=b.readInt();
        }
        @Override public void toBytes(ByteBuf b){
            b.writeByte(code).writeInt(dimension).writeLong(before).writeLong(after).writeBoolean(installed).writeInt(stock);
        }
        boolean valid(){
            if(stock<0||stock>4096)return false;
            if(code==OPEN)return before==0&&after!=0;
            if(code==CLOSED)return before!=0&&after==0;
            return code>=INSTALLED&&code<=NO_SPACE&&before!=0&&after!=0;
        }
    }
    public static final class ViewHandler implements IMessageHandler<View,IMessage>{
        @Override public IMessage onMessage(View v,MessageContext context){
            if(context.side==Side.CLIENT&&v.valid())ThornsSocketScreen.receive(context.netHandler,v.code,v.dimension,
                    v.before,v.after,v.installed,v.stock);
            return null;
        }
    }
}
