package studio.osx2.necrocraft;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

final class ThornsSocketStorage {
    private static final String ROOT="ThornsSocketSlots", INSTALLED="NecroCraftThornsSocket", VERSION="V", TAG="Tag";
    private static final int THORNS=9;
    private ThornsSocketStorage() {}
    static boolean isThorns(ItemStack stack){
        return stack!=null&&!stack.isEmpty()&&stack.getCount()==1&&RuneItem.kind(stack)==THORNS;
    }
    private static boolean valid(NBTTagCompound tag){
        return tag!=null&&tag.hasKey(INSTALLED,1)&&tag.getByte(INSTALLED)==1;
    }
    static boolean installed(ItemStack stack) { return isThorns(stack)&&valid(stack.getTagCompound()); }
    static void setInstalled(ItemStack stack,boolean on) {
        if(!isThorns(stack))return;
        NBTTagCompound tag=stack.getTagCompound();
        if(on){
            if(tag==null){tag=new NBTTagCompound();stack.setTagCompound(tag);}
            tag.setByte(INSTALLED,(byte)1);
        }else if(tag!=null){
            tag.removeTag(INSTALLED);if(tag.hasNoTags())stack.setTagCompound(null);
        }
    }
    static boolean isWorn(BestiaryProgress p){
        if(p==null||!p.system.hasKey(ROOT,10))return false;
        int[] kinds=RuneItem.worn(p);
        for(int i=0;i<kinds.length;i++)if(kinds[i]==THORNS&&valid(saved(p,i)))return true;
        return false;
    }
    private static NBTTagCompound saved(BestiaryProgress p,int slot){
        NBTTagCompound rec=p.system.getCompoundTag(ROOT).getCompoundTag(Integer.toString(slot));
        return rec.hasKey(VERSION,1)&&rec.getByte(VERSION)==1&&rec.hasKey(TAG,10)?rec.getCompoundTag(TAG):null;
    }
    static ItemStack extract(BestiaryProgress p,int slot,int old){
        if(old<0)return ItemStack.EMPTY;
        ItemStack stack=new ItemStack(RuneItem.ITEM,1,old);
        if(old==THORNS){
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
        if(isThorns(incoming)&&incoming.hasTagCompound()){
            NBTTagCompound rec=new NBTTagCompound();
            rec.setByte(VERSION,(byte)1);
            rec.setTag(TAG,incoming.getTagCompound().copy());
            root.setTag(key,rec);
        }
        if(root.hasNoTags())p.system.removeTag(ROOT);
        else p.system.setTag(ROOT,root);
    }
}
