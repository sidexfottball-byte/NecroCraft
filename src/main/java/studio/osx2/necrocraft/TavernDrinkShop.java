package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import studio.osx2.necrocraft.client.TavernDrinkScreen;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** The client selects a drink, never its price, owner, contents or amount. */
public final class TavernDrinkShop {
    public static final int OPEN=0, BOUGHT=1, POOR=2, FULL=3, CLOSED=4, WAIT=5, LOCKED=6;
    public static final int HIRE=20, LEAVE=21;
    private static boolean known(int action){return action==HIRE||action==LEAVE||action>=0&&action<TavernDrinkItem.kindCount();}
    private static final Map<EntityPlayerMP,Offer> OFFERS=new WeakHashMap<>();
    private static final SimpleNetworkWrapper NET=NetworkRegistry.INSTANCE.newSimpleChannel("necro_tav_drinks");
    private static final long SESSION_TICKS=1200L;
    private static boolean registered;
    private TavernDrinkShop() {}
    static void register(){
        if(registered)return;
        NET.registerMessage(RequestHandler.class,Request.class,0,Side.SERVER);
        NET.registerMessage(UpdateHandler.class,Update.class,1,Side.CLIENT);
        registered=true;
    }
    private static final class Offer{
        final UUID host;
        long token, expires, buyAfter=Long.MIN_VALUE;
        Offer(UUID host){this.host=host;}
        void renew(long now) {
            long next;
            do next=ThreadLocalRandom.current().nextLong();while(next==0L||next==token);
            token=next;
            expires=now+SESSION_TICKS;
        }
    }
    private static boolean nearHost(EntityPlayerMP p,EntityMercenary host){
        return p.dimension==0&&p.world==host.world&&p.isEntityAlive()&&!p.isSpectator()&&host.isEntityAlive()
                &&host.getEntityData().getBoolean("TavernResident")&&host.getEntityData().getBoolean("TavernHost")
                &&p.getDistanceSq(host)<=36.0&&p.canEntityBeSeen(host);
    }
    static void open(EntityPlayerMP p,EntityMercenary host){
        if(!registered||!nearHost(p,host))return;
        Offer offer=new Offer(host.getUniqueID());
        offer.renew(p.world.getTotalWorldTime());
        OFFERS.put(p,offer);
        send(p,OPEN,0,offer.token,-1,emeralds(p.inventory));
    }
    private static void send(EntityPlayerMP p,int code,long previous,long token,int kind,int count){
        NET.sendTo(new Update(code,p.dimension,previous,token,kind,count),p);
    }
    public static void choose(long token,int action){
        if(registered&&token!=0L&&known(action))NET.sendToServer(new Request(token,action));
    }
    private static void handle(EntityPlayerMP p,Request in){
        Offer o=OFFERS.get(p);
        if(o==null||o.token!=in.token)return;
        if(in.action==LEAVE){OFFERS.remove(p);return;}
        Entity host=p.getServerWorld().getEntityFromUuid(o.host);
        long now=p.world.getTotalWorldTime();
        if(now>=o.expires||now<o.expires-SESSION_TICKS||!(host instanceof EntityMercenary)||!nearHost(p,(EntityMercenary)host)){
            OFFERS.remove(p);send(p,CLOSED,in.token,0,-1,0);
            if(in.action==HIRE)p.sendStatusMessage(new TextComponentTranslation("necrocraft.tavern.drink.closed"),true);
            return;
        }
        if(in.action==HIRE){
            OFFERS.remove(p);
            MercenaryCompany.tavernOffer(p,host.getPosition().north(4));
            return;
        }
        // Replays of the same click are rejected, including two packets processed in the same server tick.
        o.renew(now);
        int code=now<o.buyAfter?WAIT:in.action==TavernDrinkEffects.ROYAL&&TavernRep.rank(p)<2?LOCKED:exchange(p.inventory,in.action);
        if(code==BOUGHT){
            o.buyAfter=now+10L; // deliberate physical double clicks cannot buy twice, even after an ACK
            p.inventoryContainer.detectAndSendChanges();
        }
        send(p,code,in.token,o.token,in.action,emeralds(p.inventory));
    }
    static int emeralds(InventoryPlayer inv){
        int total=0;
        for(ItemStack s:inv.mainInventory)if(s.getItem()==Items.EMERALD)total+=s.getCount();
        return total;
    }
    /** No throwing/dropping items is used. Reject before debit if no output slot is usable. */
    static int exchange(InventoryPlayer inv,int kind){
        if(kind<0||kind>=TavernDrinkItem.kindCount())return CLOSED;
        int price=TavernDrinkItem.price(kind);
        if(emeralds(inv)<price)return POOR;
        ItemStack cup=TavernDrinkItem.mug(kind);
        int empty=-1,dest=-1;
        for(int slot=0;slot<inv.mainInventory.size();slot++){
            ItemStack s=inv.mainInventory.get(slot);
            if(s.isEmpty()){if(empty<0)empty=slot;continue;}
            if(s.isItemEqual(cup)&&ItemStack.areItemStackTagsEqual(s,cup)&&s.getCount()<Math.min(s.getMaxStackSize(),inv.getInventoryStackLimit())){
                dest=slot;break;
            }
        }
        if(dest<0)dest=empty;
        if(dest<0)return FULL;
        int due=price;
        for(int slot=0;slot<inv.mainInventory.size()&&due>0;slot++){
            ItemStack s=inv.mainInventory.get(slot);
            if(s.getItem()!=Items.EMERALD)continue;
            int n=Math.min(due,s.getCount());s.shrink(n);due-=n;
            if(s.isEmpty())inv.mainInventory.set(slot,ItemStack.EMPTY);
        }
        ItemStack prior=inv.mainInventory.get(dest);
        if(prior.isEmpty())inv.mainInventory.set(dest,cup);else prior.grow(1);
        inv.markDirty();
        return BOUGHT;
    }
    public static final class Request implements IMessage{
        long token;
        int action=-1;
        public Request(){}
        Request(long token,int action){this.token=token;this.action=action;}
        @Override public void fromBytes(ByteBuf b) {
            action=-1;
            if(b.readableBytes()!=9){b.skipBytes(b.readableBytes());return;}
            token=b.readLong();action=b.readUnsignedByte();
        }
        @Override public void toBytes(ByteBuf b){b.writeLong(token).writeByte(action);}
        boolean valid(){return token!=0L&&known(action);}
    }
    public static final class RequestHandler implements IMessageHandler<Request,IMessage>{
        @Override public IMessage onMessage(Request input,MessageContext context){
            if(context.side!=Side.SERVER||!input.valid())return null;
            NetHandlerPlayServer handler=context.getServerHandler();
            EntityPlayerMP p=handler.player;
            if(p!=null)p.getServerWorld().addScheduledTask(()->{
                if(p.connection==handler&&handler.netManager.isChannelOpen())handle(p,input);
            });
            return null;
        }
    }
    public static final class Update implements IMessage{
        int code=-1,dimension,kind,count;
        long previous,token;
        public Update(){}
        Update(int code,int dimension,long previous,long token,int kind,int count){
            this.code=code;this.dimension=dimension;this.previous=previous;this.token=token;this.kind=kind;this.count=count;
        }
        @Override public void fromBytes(ByteBuf b){
            code=-1;
            if(b.readableBytes()!=26){b.skipBytes(b.readableBytes());return;}
            code=b.readUnsignedByte();dimension=b.readInt();previous=b.readLong();token=b.readLong();
            kind=b.readByte();count=b.readInt();
        }
        @Override public void toBytes(ByteBuf b){
            b.writeByte(code).writeInt(dimension).writeLong(previous).writeLong(token).writeByte(kind).writeInt(count);
        }
        boolean valid(){
            if(count<0||count>4096)return false;
            if(code==OPEN)return previous==0L&&token!=0L&&kind==-1;
            if(code==CLOSED)return previous!=0L&&token==0L&&kind==-1;
            return (code>=BOUGHT&&code<=FULL||code==WAIT||code==LOCKED)&&previous!=0L&&token!=0L&&kind>=0&&kind<TavernDrinkItem.kindCount();
        }
    }
    public static final class UpdateHandler implements IMessageHandler<Update,IMessage>{
        @Override public IMessage onMessage(Update in,MessageContext ctx){
            if(ctx.side==Side.CLIENT&&in.valid())TavernDrinkScreen.receive(ctx.netHandler,in.code,in.dimension,
                    in.previous,in.token,in.kind,in.count);
            return null;
        }
    }
}
