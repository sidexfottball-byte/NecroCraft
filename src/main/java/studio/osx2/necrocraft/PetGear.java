package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;

final class PetGear {
    static final EntityEquipmentSlot[] SLOTS={EntityEquipmentSlot.MAINHAND,EntityEquipmentSlot.HEAD,
            EntityEquipmentSlot.CHEST,EntityEquipmentSlot.LEGS,EntityEquipmentSlot.FEET};
    private static final String TAG="NecroIssuedGear";
    private PetGear() {}

    static boolean supports(ServantType type) {
        return type==ServantType.ZOMBIE || type==ServantType.HUSK || type==ServantType.ZOMBIE_VILLAGER
                || type==ServantType.ZOMBIE_PIGMAN || type==ServantType.SKELETON
                || type==ServantType.STRAY || type==ServantType.WITHER_SKELETON;
    }

    static boolean issued(EntityLiving pet,int index) { return pet.getEntityData().getCompoundTag(TAG).hasKey("S"+index); }

    static boolean change(EntityPlayerMP owner,EntityLiving pet,int index,boolean remove) {
        if(index<0 || index>=SLOTS.length || !supports(ServantType.of(pet))) return false;
        EntityEquipmentSlot slot=SLOTS[index];
        NBTTagCompound data=pet.getEntityData().getCompoundTag(TAG);
        String key="S"+index;
        if(remove && !data.hasKey(key)) return false;
        ItemStack source=owner.getHeldItemMainhand();
        if(!remove && (source.isEmpty() || !(index==0 ? source.getItem() instanceof ItemSword
                : source.getItem() instanceof ItemArmor && ((ItemArmor)source.getItem()).armorType==slot))) return false;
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
