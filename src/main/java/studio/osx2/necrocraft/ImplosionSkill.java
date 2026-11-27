package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

final class ImplosionSkill implements CreeperSkill {
    private static final Map<EntityCreature, Pull> PULLS = new WeakHashMap<>();

    @Override
    public int slot() { return 4; }

    @Override
    public int cooldownSeconds() { return CreeperSkills.CONFIG.implosionCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityCreeper creeper, int rank, boolean alternate) {
        NecroCraftConfig.CreeperSkills config = CreeperSkills.CONFIG;
        double radius = atRank(config.implosionFirstRadius, config.implosionLastRadius, rank);
        Vec3d center = CreeperSkills.middle(creeper);
        List<EntityLiving> victims = creeper.world.getEntitiesWithinAABB(EntityLiving.class,
                creeper.getEntityBoundingBox().grow(radius), target -> eligible(target)
                        && target.getDistanceSq(creeper) <= radius * radius
                        && creeper.world.rayTraceBlocks(center, CreeperSkills.middle(target), false, true, false) == null);
        if (victims.isEmpty()) {
            CreeperSkills.status(owner, "implosion_targets");
            return false;
        }
        creeper.getNavigator().clearPath();
        long deadline = creeper.world.getTotalWorldTime() + ParrotSkills.scale(config.implosionPullTicks);
        PULLS.put(creeper, new Pull(victims, deadline, ParrotSkills.scale(config.implosionPullSpeed),
                ParrotSkills.scale((double) config.implosionBlastRadius), ParrotSkills.scale((float) config.implosionDamage)));
        creeper.playSound(SoundEvents.BLOCK_PORTAL_TRIGGER, .55F, .7F);
        return true;
    }

    boolean tick(EntityCreeper creeper, EntityPlayerMP owner) {
        Pull pull = PULLS.get(creeper);
        if (pull == null) return false;
        if (owner == null || !CreeperSkills.active(owner, creeper) || creeper.getDistanceSq(owner)
                > CreeperSkills.CONFIG.commandRange * CreeperSkills.CONFIG.commandRange) {
            PULLS.remove(creeper);
            return false;
        }
        WorldServer world = (WorldServer) creeper.world;
        Vec3d center = CreeperSkills.middle(creeper);
        creeper.getNavigator().clearPath();
        creeper.motionX = creeper.motionZ = 0;
        if (world.getTotalWorldTime() >= pull.until) {
            PULLS.remove(creeper);
            CreeperSkills.blast(creeper, center, pull.blastRadius, pull.damage);
            return false;
        }
        for (EntityLiving target : pull.victims) {
            if (!eligible(target) || target.world != world || world.getEntityByID(target.getEntityId()) != target) continue;
            Vec3d from = CreeperSkills.middle(target);
            Vec3d delta = center.subtract(from);
            double remaining = delta.lengthVector();
            if (remaining <= .55 || world.rayTraceBlocks(center, from, false, true, false) != null) continue;
            Vec3d move = delta.scale(Math.min(remaining - .55, pull.speed) / remaining);
            target.getNavigator().clearPath();
            target.motionX = target.motionY = target.motionZ = 0;
            target.move(MoverType.SELF, move.x, move.y, move.z);
            target.fallDistance = 0;
        }
        if (creeper.ticksExisted % 3 == 0) {
            world.spawnParticle(EnumParticleTypes.PORTAL, center.x, center.y, center.z,
                    27, .62, .42, .62, .18);
        }
        return true;
    }

    private static boolean eligible(EntityLiving target) {
        return !target.isRiding() && !target.isBeingRidden() && ServantSkills.canControl(target);
    }

    static boolean charging(EntityCreature servant) { return PULLS.containsKey(servant); }

    static void clearSession() { PULLS.clear(); }

    private static final class Pull {
        final List<EntityLiving> victims;
        final long until;

        final double speed;
        final double blastRadius;
        final float damage;

        Pull(List<EntityLiving> victims, long until, double speed, double blastRadius, float damage) {
            this.victims = victims;
            this.until = until;
            this.speed = speed;
            this.blastRadius = blastRadius;
            this.damage = damage;
        }
    }
}
