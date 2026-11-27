package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;

final class ThrownHandSkill implements ZombieSkill {
    @Override
    public int slot() { return 1; }

    @Override
    public int cooldownSeconds() { return NecroCraftConfig.ZOMBIE_SKILLS.handCooldownSeconds; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityZombie zombie, EntityLivingBase target, int rank) {
        NecroCraftConfig.ZombieSkills config = NecroCraftConfig.ZOMBIE_SKILLS;
        if (!(target instanceof EntityLiving) || !ServantSkills.canControl((EntityLiving) target)
                || zombie.getDistanceSq(target) > (double) config.handRange * config.handRange
                || !zombie.getEntitySenses().canSee(target)) {
            return false;
        }
        EntityZombieEffect effect = new EntityZombieEffect(zombie.world);
        effect.launch(zombie, (EntityLiving) target,
                ServantSkills.durationTicks(config.handRankOneSeconds, config.handRankSixSeconds, rank));
        return zombie.world.spawnEntity(effect);
    }
}
