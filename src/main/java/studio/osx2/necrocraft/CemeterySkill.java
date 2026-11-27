package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

final class CemeterySkill implements ZombieSkill {
    @Override
    public int slot() { return 4; }

    @Override
    public int cooldownSeconds() { return NecroCraftConfig.ZOMBIE_SKILLS.graveCooldownSeconds; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityZombie zombie, EntityLivingBase target, int rank) {
        NecroCraftConfig.ZombieSkills config = NecroCraftConfig.ZOMBIE_SKILLS;
        double radius = ParrotSkills.scale(config.graveRankOneRadius + (config.graveRankSixRadius - config.graveRankOneRadius)
                * (rank - 1.0) / (SoulProgress.MAX_RANK - 1));
        long duration = ParrotSkills.scale(20L * config.graveHoldSeconds);
        boolean held = false;
        for (EntityLiving enemy : zombie.world.getEntitiesWithinAABB(EntityLiving.class,
                zombie.getEntityBoundingBox().grow(radius), ServantSkills::canControl)) {
            if (enemy.getDistanceSq(zombie) > radius * radius) continue;
            BlockPos ground = enemy.getPosition().down();
            if (!zombie.world.isBlockLoaded(ground)
                    || !zombie.world.getBlockState(ground).isSideSolid(zombie.world, ground, EnumFacing.UP)
                    || !PinArrowSkill.hold(enemy, duration)) continue;
            EntityZombieEffect effect = new EntityZombieEffect(zombie.world);
            effect.place(EntityZombieEffect.GRAVE_HAND, enemy.posX, ground.getY() + 1.3, enemy.posZ, 0, duration);
            zombie.world.spawnEntity(effect);
            held = true;
        }
        if (!held) ZombieSkills.status(owner, "no_enemies");
        return held;
    }
}
