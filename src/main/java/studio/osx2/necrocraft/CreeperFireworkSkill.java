package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

final class CreeperFireworkSkill implements CreeperSkill {
    @Override
    public int slot() { return 1; }

    @Override
    public int cooldownSeconds() { return CreeperSkills.CONFIG.fireworkCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityCreeper creeper, int rank, boolean alternate) {
        NecroCraftConfig.CreeperSkills config = CreeperSkills.CONFIG;
        WorldServer world = owner.getServerWorld();
        double radius = ParrotSkills.scale((double) config.fireworkRadius);
        Vec3d flash = CreeperSkills.middle(creeper);
        long duration = ServantSkills.durationTicks(config.blindFirstSeconds, config.blindLastSeconds, rank);
        for (EntityLiving mob : world.getEntitiesWithinAABB(EntityLiving.class, creeper.getEntityBoundingBox().grow(radius),
                target -> ServantSkills.canControl(target) && target.getDistanceSq(creeper) <= radius * radius)) {
            if (world.rayTraceBlocks(flash, mob.getPositionEyes(1), false, true, false) == null) {
                CreeperControl.blind(mob, duration);
            }
        }
        world.spawnParticle(EnumParticleTypes.FIREWORKS_SPARK, flash.x, flash.y + .4, flash.z,
                85, .69, .51, .69, .24);
        world.spawnParticle(EnumParticleTypes.END_ROD, flash.x, flash.y + .5, flash.z,
                24, .52, .48, .52, .09);
        creeper.playSound(SoundEvents.ENTITY_FIREWORK_BLAST, 1.4F, 1.1F);
        return true;
    }
}
