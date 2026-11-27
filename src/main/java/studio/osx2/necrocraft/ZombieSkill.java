package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;

import javax.annotation.Nullable;

interface ZombieSkill extends ServantSkill {
    @Override
    default ServantType servantType() {
        return ServantType.ZOMBIE;
    }

    int cooldownSeconds();

    boolean activate(EntityPlayerMP owner, EntityZombie zombie, @Nullable EntityLivingBase target, int rank);
}
