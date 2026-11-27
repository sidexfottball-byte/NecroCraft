package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;

final class MarauderSkill implements ZombieSkill {
    private static final String ORIGINAL = "necrocraft.marauder_original";
    private static final String UNTIL = "necrocraft.marauder_until";

    @Override
    public int slot() { return 3; }

    @Override
    public int cooldownSeconds() { return NecroCraftConfig.ZOMBIE_SKILLS.marauderCooldownSeconds; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityZombie zombie, EntityLivingBase target, int rank) {
        NecroCraftConfig.ZombieSkills config = NecroCraftConfig.ZOMBIE_SKILLS;
        NBTTagCompound data = zombie.getEntityData();
        if (target == null || zombie.getDistanceSq(target) > config.marauderReach * config.marauderReach
                || !zombie.getEntitySenses().canSee(target) || data.hasKey(ORIGINAL)) {
            return false;
        }
        ItemStack weapon = target.getHeldItemMainhand().copy();
        Item item = weapon.getItem();
        if (weapon.isEmpty() || !(item instanceof ItemSword || item instanceof ItemAxe || item instanceof ItemBow)) {
            return false;
        }
        data.setTag(ORIGINAL, zombie.getHeldItemMainhand().writeToNBT(new NBTTagCompound()));
        data.setLong(UNTIL, zombie.world.getTotalWorldTime()
                + ServantSkills.durationTicks(config.marauderRankOneSeconds, config.marauderRankSixSeconds, rank));
        weapon.setCount(1);
        zombie.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, weapon);
        return true;
    }

    static void tick(EntityZombie zombie) {
        if (zombie.getEntityData().hasKey(ORIGINAL) && zombie.world.getTotalWorldTime() >= zombie.getEntityData().getLong(UNTIL)) {
            restoreOnJoin(zombie);
        }
    }

    static void restoreOnJoin(EntityZombie zombie) {
        NBTTagCompound data = zombie.getEntityData();
        if (data.hasKey(ORIGINAL)) {
            zombie.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(data.getCompoundTag(ORIGINAL)));
            data.removeTag(ORIGINAL);
            data.removeTag(UNTIL);
        }
    }
}
