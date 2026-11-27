package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;

final class FalseHissSkill implements CreeperSkill {
    @Override
    public int slot() { return 0; }

    @Override
    public int cooldownSeconds() { return CreeperSkills.CONFIG.hissCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityCreeper creeper, int rank, boolean alternate) {
        NecroCraftConfig.CreeperSkills config = CreeperSkills.CONFIG;
        double radius = atRank(config.hissFirstRadius, config.hissLastRadius, rank);
        Vec3d origin = creeper.getPositionVector();
        for (EntityLiving mob : creeper.world.getEntitiesWithinAABB(EntityLiving.class, creeper.getEntityBoundingBox().grow(radius),
                target -> !target.isAIDisabled() && ServantSkills.canControl(target) && target.getDistanceSq(creeper) <= radius * radius)) {
            CreeperControl.fear(mob, origin, ParrotSkills.scale(20L * config.fearSeconds));
        }
        creeper.playSound(SoundEvents.ENTITY_CREEPER_PRIMED, 1.2F, 1.08F);
        owner.getServerWorld().spawnParticle(EnumParticleTypes.SMOKE_NORMAL,
                creeper.posX, creeper.posY + creeper.height * .72, creeper.posZ, 19, .35, .26, .35, .04);
        return true;
    }
}
