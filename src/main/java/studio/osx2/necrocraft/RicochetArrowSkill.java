package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;

final class RicochetArrowSkill implements ServantSkill {
    @Override
    public ServantType servantType() {
        return ServantType.SKELETON;
    }

    @Override
    public int slot() {
        return 4;
    }

    void onHit(EntityPlayerMP owner, EntitySkeleton archer, EntityLivingBase first, float originalDamage) {
        if (!(first instanceof IMob)) {
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null) {
            return;
        }
        int rank = unlockedRank(progress);
        long now = Servants.worldTime(owner);
        if (rank == 0 || now < progress.skillReadyAt(servantType(), slot())) {
            return;
        }
        NecroCraftConfig.SkeletonSkills config = NecroCraftConfig.SKELETON_SKILLS;
        WorldServer world = owner.getServerWorld();
        int targets = SkeletonArrowSkills.rankValue(config.ricochetRankOneTargets, config.ricochetRankSixTargets, rank);
        Set<EntityLivingBase> visited = new HashSet<>();
        visited.add(first);
        EntityLivingBase reached = first;
        for (int i = 1; i < targets; i++) {
            EntityLiving next = nearest(world, reached, visited, config.ricochetJumpRange);
            if (next == null) {
                break;
            }
            if (i == 1) {
                progress.setSkillReadyAt(servantType(), slot(), now + 20L * config.ricochetCooldownSeconds);
            }
            visited.add(next);
            SkeletonArrowSkills.trace(world, SkeletonArrowSkills.middle(reached), SkeletonArrowSkills.middle(next));
            next.attackEntityFrom(new RicochetDamage(archer), (float) (originalDamage * config.ricochetDamageFraction));
            reached = next;
        }
    }

    @Nullable
    private static EntityLiving nearest(WorldServer world, EntityLivingBase from, Set<EntityLivingBase> visited, int radius) {
        EntityLiving nearest = null;
        double maxDistance = (double) radius * radius;
        Vec3d start = SkeletonArrowSkills.middle(from);
        for (EntityLiving candidate : world.getEntitiesWithinAABB(EntityLiving.class, from.getEntityBoundingBox().grow(radius),
                mob -> mob instanceof IMob && !visited.contains(mob) && ServantAi.isAttackable(mob))) {
            double distance = from.getDistanceSq(candidate);
            if (distance <= maxDistance && world.rayTraceBlocks(start, SkeletonArrowSkills.middle(candidate), false, true, false) == null) {
                maxDistance = distance;
                nearest = candidate;
            }
        }
        return nearest;
    }

    static boolean isRicochet(DamageSource source) {
        return source instanceof RicochetDamage;
    }

    private static final class RicochetDamage extends EntityDamageSource {
        RicochetDamage(EntitySkeleton archer) {
            super("arrow", archer);
            setProjectile();
        }
    }
}
