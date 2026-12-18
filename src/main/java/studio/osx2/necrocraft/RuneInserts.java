package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import studio.osx2.necrocraft.client.RuneInsertScreen;

/**
 * One removable insert for each of the six runes that had none: Blood, Thunder, Flame, Shadow, Greed and Recovery.
 * Frost and Thorns keep their own older inserts. All six share this item (metadata = index in {@link #KINDS}),
 * one storage format on the rune, and one window at the rune table.
 */
@Mod.EventBusSubscriber(modid=NecroCraft.ID)
public final class RuneInserts {
    /** Rune kinds (indices into RuneItem.KINDS) that take an insert here, in item metadata order. */
    public static final int[] KINDS={4,6,8,15,13,14};
    public static final String[] NAMES={"blood","thunder","flame","shadow","greed","recovery"};
    public static final Item ITEM=new InsertItem();
    private static final String INSTALLED="NecroCraftInsert", ROOT="RuneInsertSlots", VERSION="V", TAG="Tag";
    private static final SimpleNetworkWrapper NET=NetworkRegistry.INSTANCE.newSimpleChannel("necro_rune_insert");
    private static final Map<EntityPlayerMP,Session> LIVE=new WeakHashMap<>();
    public static final int INSERT=0, EXTRACT=1, CANCEL=2;
    public static final int OPEN=0, DONE_INSTALL=1, DONE_EXTRACT=2, NO_INSERT=3, NO_SPACE=4, CLOSED=5;
    private static final long WINDOW=1200L;
    private static boolean registered;

    private RuneInserts(){}

    public static int index(int kind){
        for(int i=0;i<KINDS.length;i++)if(KINDS[i]==kind)return i;
        return -1;
    }
    static boolean handles(int kind){return index(kind)>=0;}
    static boolean eligible(ItemStack stack){
        return stack!=null&&!stack.isEmpty()&&stack.getCount()==1&&handles(RuneItem.kind(stack));
    }
    private static boolean valid(NBTTagCompound tag){return tag!=null&&tag.hasKey(INSTALLED,1)&&tag.getByte(INSTALLED)==1;}
    public static boolean installed(ItemStack stack){return eligible(stack)&&valid(stack.getTagCompound());}
    static void setInstalled(ItemStack stack,boolean on){
        if(!eligible(stack))return;
        NBTTagCompound tag=stack.getTagCompound();
        if(on){
            if(tag==null){tag=new NBTTagCompound();stack.setTagCompound(tag);}
            tag.setByte(INSTALLED,(byte)1);
        }else if(tag!=null){
            tag.removeTag(INSTALLED);if(tag.hasNoTags())stack.setTagCompound(null);
        }
    }

    // ---------------------------------------------------------------------------- what is worn (kept with the System records)

    /** True when the rune of this kind is worn and carries its insert. */
    static boolean isWorn(BestiaryProgress p,int kind){
        if(p==null||!p.system.hasKey(ROOT,10))return false;
        int[] worn=RuneItem.worn(p);
        for(int i=0;i<worn.length;i++)if(worn[i]==kind&&valid(saved(p,i)))return true;
        return false;
    }
    private static NBTTagCompound saved(BestiaryProgress p,int slot){
        NBTTagCompound rec=p.system.getCompoundTag(ROOT).getCompoundTag(Integer.toString(slot));
        return rec.hasKey(VERSION,1)&&rec.getByte(VERSION)==1&&rec.hasKey(TAG,10)?rec.getCompoundTag(TAG):null;
    }
    static ItemStack extract(BestiaryProgress p,int slot,int old){
        if(old<0)return ItemStack.EMPTY;
        ItemStack stack=new ItemStack(RuneItem.ITEM,1,old);
        if(handles(old)){
            NBTTagCompound tag=saved(p,slot);
            if(tag!=null){
                stack.setTagCompound(tag.copy());
                if(!installed(stack))setInstalled(stack,false);
            }
        }
        return stack;
    }
    static void remember(BestiaryProgress p,int slot,ItemStack incoming){
        if(slot<0||slot>=RuneItem.SLOTS)return;
        String key=Integer.toString(slot);
        NBTTagCompound root=p.system.getCompoundTag(ROOT);
        root.removeTag(key);
        if(eligible(incoming)&&incoming.hasTagCompound()){
            NBTTagCompound rec=new NBTTagCompound();
            rec.setByte(VERSION,(byte)1);
            rec.setTag(TAG,incoming.getTagCompound().copy());
            root.setTag(key,rec);
        }
        if(root.hasNoTags())p.system.removeTag(ROOT);
        else p.system.setTag(ROOT,root);
    }

    // ---------------------------------------------------------------------------- the item

    private static final class InsertItem extends Item {
        InsertItem(){
            setRegistryName(NecroCraft.ID,"rune_insert");
            setUnlocalizedName(NecroCraft.ID+".rune_insert");
            setCreativeTab(CreativeTabs.MATERIALS);
            setHasSubtypes(true);
            setMaxStackSize(16);
        }
        @Override public String getUnlocalizedName(ItemStack stack){
            int i=Math.max(0,Math.min(NAMES.length-1,stack.getMetadata()));
            return "item."+NecroCraft.ID+".rune_insert_"+NAMES[i];
        }
        @Override public void getSubItems(CreativeTabs tab,NonNullList<ItemStack> items){
            if(isInCreativeTab(tab))for(int i=0;i<NAMES.length;i++)items.add(new ItemStack(this,1,i));
        }
        @SideOnly(Side.CLIENT)
        @Override public void addInformation(ItemStack stack,World w,List<String> tool,ITooltipFlag flag){
            int i=Math.max(0,Math.min(NAMES.length-1,stack.getMetadata()));
            tool.add(I18n.format("necrocraft.rune_insert.for",I18n.format("item.necrocraft.rune_"+RuneItem.KINDS[KINDS[i]]+".name")));
            tool.add(I18n.format("necrocraft.rune_insert."+NAMES[i]+".rule"));
            tool.add(I18n.format("necrocraft.rune_insert.where"));
        }
    }
    @SubscribeEvent public static void items(RegistryEvent.Register<Item> e){e.getRegistry().register(ITEM);}
    @Mod.EventBusSubscriber(modid=NecroCraft.ID,value=Side.CLIENT)
    public static final class Models{
        @SubscribeEvent public static void models(ModelRegistryEvent e){
            for(int i=0;i<NAMES.length;i++)
                ModelLoader.setCustomModelResourceLocation(ITEM,i,
                    new ModelResourceLocation(NecroCraft.ID+":rune_insert_"+NAMES[i],"inventory"));
        }
    }
    static boolean material(ItemStack s,int kind){
        return !s.isEmpty()&&s.getItem()==ITEM&&s.getMetadata()==index(kind)&&!s.hasTagCompound();
    }

    // ---------------------------------------------------------------------------- the window at the rune table

    static void register(){
        if(registered)return;
        NET.registerMessage(IntentHandler.class,Intent.class,0,Side.SERVER);
        NET.registerMessage(ViewHandler.class,View.class,1,Side.CLIENT);
        registered=true;
    }
    private static final class Session {
        final WorldServer world;
        final BlockPos table;
        final int slot,kind;
        long nonce,until;
        ItemStack preview;
        Session(WorldServer world,BlockPos table,int slot,int kind){
            this.world=world;this.table=table.toImmutable();this.slot=slot;this.kind=kind;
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
        ItemStack held=p.getHeldItemMainhand();
        if(!eligible(held)){
            p.sendStatusMessage(new TextComponentTranslation("necrocraft.rune_insert.hold"),true);
            return;
        }
        Session s=new Session(p.getServerWorld(),table,p.inventory.currentItem,RuneItem.kind(held));
        s.renew(p);LIVE.put(p,s);
        send(p,s,OPEN,0);
    }
    /** Switching to another socket window revokes this one and its nonce. */
    static void cancelFor(EntityPlayerMP p){
        Session s=LIVE.remove(p);
        if(s!=null)send(p,s,CLOSED,s.nonce);
    }
    public static void choose(long nonce,int operation){
        if(registered&&nonce!=0&&operation>=INSERT&&operation<=CANCEL)NET.sendToServer(new Intent(nonce,operation));
    }
    private static void send(EntityPlayerMP p,Session s,int result,long previous){
        int index=index(s.kind);
        if(result==CLOSED){NET.sendTo(new View(result,p.dimension,previous,0,false,0,index),p);return;}
        NET.sendTo(new View(result,p.dimension,previous,s.nonce,installed(s.preview),supplies(p.inventory,s.kind),index),p);
    }
    private static void handle(EntityPlayerMP p,Intent in){
        Session s=LIVE.get(p);
        if(s==null||s.nonce!=in.nonce)return;
        if(in.operation==CANCEL){LIVE.remove(p);return;}
        ItemStack now=p.getHeldItemMainhand();
        long tick=s.world.getTotalWorldTime();
        if(tick>=s.until||tick<s.until-WINDOW||p.inventory.currentItem!=s.slot||p.openContainer!=p.inventoryContainer
                ||!near(p,s.world,s.table)||!eligible(now)||RuneItem.kind(now)!=s.kind||!ItemStack.areItemStacksEqual(s.preview,now)){
            LIVE.remove(p);send(p,s,CLOSED,in.nonce);return;
        }
        if(installed(now)!=(in.operation==EXTRACT)){
            LIVE.remove(p);send(p,s,CLOSED,in.nonce);return;
        }
        int result=exchange(p.inventory,now,in.operation);
        s.renew(p);
        if(result==DONE_INSTALL||result==DONE_EXTRACT)p.inventoryContainer.detectAndSendChanges();
        send(p,s,result,in.nonce);
    }
    static int supplies(InventoryPlayer p,int kind){
        int n=material(p.offHandInventory.get(0),kind)?p.offHandInventory.get(0).getCount():0;
        for(ItemStack s:p.mainInventory)if(material(s,kind))n+=s.getCount();
        return n;
    }
    /** Both input and output are planned before any irreversible inventory change. */
    static int exchange(InventoryPlayer bag,ItemStack rune,int op){
        if(!eligible(rune))return CLOSED;
        int kind=RuneItem.kind(rune);
        if(op==INSERT&&!installed(rune)){
            ItemStack material=ItemStack.EMPTY;
            for(ItemStack s:bag.mainInventory)if(material(s,kind)){material=s;break;}
            if(material.isEmpty()&&material(bag.offHandInventory.get(0),kind))material=bag.offHandInventory.get(0);
            if(material.isEmpty())return NO_INSERT;
            material.shrink(1);
            setInstalled(rune,true);
            bag.markDirty();return DONE_INSTALL;
        }
        if(op==EXTRACT&&installed(rune)){
            int dest=-1,empty=-1;
            for(int slot=0;slot<bag.mainInventory.size();slot++){
                ItemStack s=bag.mainInventory.get(slot);
                if(s.isEmpty()){if(empty<0)empty=slot;continue;}
                if(material(s,kind)&&s.getCount()<Math.min(bag.getInventoryStackLimit(),s.getMaxStackSize())){dest=slot;break;}
            }
            if(dest<0)dest=empty;
            if(dest<0)return NO_SPACE;
            ItemStack at=bag.mainInventory.get(dest);
            if(at.isEmpty())bag.mainInventory.set(dest,new ItemStack(ITEM,1,index(kind)));
            else at.grow(1);
            setInstalled(rune,false);
            bag.markDirty();return DONE_EXTRACT;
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
        int code=-1,dimension,stock,kind;
        long before,after;
        boolean installed;
        public View(){}
        View(int code,int dimension,long before,long after,boolean installed,int stock,int kind){
            this.code=code;this.dimension=dimension;this.before=before;this.after=after;this.installed=installed;
            this.stock=stock;this.kind=kind;
        }
        @Override public void fromBytes(ByteBuf b){
            code=-1;
            if(b.readableBytes()!=27){b.skipBytes(b.readableBytes());return;}
            code=b.readUnsignedByte();dimension=b.readInt();before=b.readLong();after=b.readLong();
            installed=b.readBoolean();stock=b.readInt();kind=b.readUnsignedByte();
        }
        @Override public void toBytes(ByteBuf b){
            b.writeByte(code).writeInt(dimension).writeLong(before).writeLong(after).writeBoolean(installed).writeInt(stock).writeByte(kind);
        }
        boolean valid(){
            if(stock<0||stock>4096||kind<0||kind>=NAMES.length)return false;
            if(code==OPEN)return before==0&&after!=0;
            if(code==CLOSED)return before!=0&&after==0;
            return code>=DONE_INSTALL&&code<=NO_SPACE&&before!=0&&after!=0;
        }
    }
    public static final class ViewHandler implements IMessageHandler<View,IMessage>{
        @Override public IMessage onMessage(View v,MessageContext context){
            if(context.side==Side.CLIENT&&v.valid())RuneInsertScreen.receive(context.netHandler,v.code,v.dimension,
                    v.before,v.after,v.installed,v.stock,v.kind);
            return null;
        }
    }
}
