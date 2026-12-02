package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;

public final class PetGear {
    static final EntityEquipmentSlot[] SLOTS={EntityEquipmentSlot.MAINHAND,EntityEquipmentSlot.HEAD,
            EntityEquipmentSlot.CHEST,EntityEquipmentSlot.LEGS,EntityEquipmentSlot.FEET};
    private static final String TAG="NecroIssuedGear";
    private PetGear() {}

    public static boolean supports(ServantType type) {
        return type==ServantType.ZOMBIE || type==ServantType.HUSK || type==ServantType.ZOMBIE_VILLAGER
                || type==ServantType.ZOMBIE_PIGMAN || type==ServantType.SKELETON
                || type==ServantType.STRAY || type==ServantType.WITHER_SKELETON;
    }

    static boolean issued(EntityLiving pet,int index) { return pet.getEntityData().getCompoundTag(TAG).hasKey("S"+index); }

    private static boolean matches(ItemStack stack,int index) {
        return !stack.isEmpty() && (index==0 ? stack.getItem() instanceof ItemSword
                : stack.getItem() instanceof ItemArmor && ((ItemArmor)stack.getItem()).armorType==SLOTS[index]);
    }

    static boolean canOffer(ItemStack stack) {
        for(int i=0;i<SLOTS.length;i++) if(matches(stack,i)) return true;
        return false;
    }

    public static ItemStack source(net.minecraft.entity.player.EntityPlayer owner,int index) {
        if(index<0 || index>=SLOTS.length) return ItemStack.EMPTY;
        if(matches(owner.getHeldItemMainhand(),index)) return owner.getHeldItemMainhand();
        for(ItemStack stack:owner.inventory.mainInventory) if(matches(stack,index)) return stack;
        return ItemStack.EMPTY;
    }

    static boolean change(EntityPlayerMP owner,EntityLiving pet,int index,boolean remove) {
        if(index<0 || index>=SLOTS.length || !supports(ServantType.of(pet))) return false;
        EntityEquipmentSlot slot=SLOTS[index];
        NBTTagCompound data=pet.getEntityData().getCompoundTag(TAG);
        String key="S"+index;
        if(remove && !data.hasKey(key)) return false;
        ItemStack source=remove ? ItemStack.EMPTY : source(owner,index);
        if(!remove && source.isEmpty()) return false;
        if(index==0 && pet instanceof net.minecraft.entity.monster.EntityZombie)
            MarauderSkill.restoreOnJoin((net.minecraft.entity.monster.EntityZombie)pet);
        ItemStack old=data.hasKey(key)?pet.getItemStackFromSlot(slot):ItemStack.EMPTY;
        ItemStack next;
        if(remove) {
            next=new ItemStack(data.getCompoundTag(key));
            data.removeTag(key);
        } else {
            if(!data.hasKey(key)) data.setTag(key,pet.getItemStackFromSlot(slot).writeToNBT(new NBTTagCompound()));
            next=source.splitStack(1);
        }
        pet.getEntityData().setTag(TAG,data);
        pet.setItemStackToSlot(slot,next);
        pet.setDropChance(slot,0);
        if(index==0) ServantAi.install(pet);
        give(owner,pet,old);
        owner.inventory.markDirty();
        owner.inventoryContainer.detectAndSendChanges();
        return true;
    }

    static void release(EntityLiving pet,EntityPlayerMP owner) {
        NBTTagCompound data=pet.getEntityData().getCompoundTag(TAG);
        if(data.hasKey("S0") && pet instanceof net.minecraft.entity.monster.EntityZombie)
            MarauderSkill.restoreOnJoin((net.minecraft.entity.monster.EntityZombie)pet);
        pet.getEntityData().removeTag(TAG);
        for(int i=0;i<SLOTS.length;i++) if(data.hasKey("S"+i)) {
            ItemStack stack=pet.getItemStackFromSlot(SLOTS[i]);
            pet.setItemStackToSlot(SLOTS[i],ItemStack.EMPTY);
            give(owner,pet,stack);
        }
    }

    private static void give(EntityPlayerMP owner,EntityLiving pet,ItemStack stack) {
        if(stack.isEmpty()) return;
        if(owner!=null && owner.isEntityAlive()) owner.inventory.addItemStackToInventory(stack);
        if(stack.isEmpty()) return;
        EntityItem dropped=owner!=null && owner.isEntityAlive()?owner.dropItem(stack,false):pet.entityDropItem(stack,0);
        if(dropped!=null && owner!=null) dropped.setOwner(owner.getName());
    }
}
