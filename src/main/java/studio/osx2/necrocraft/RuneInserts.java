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
}
