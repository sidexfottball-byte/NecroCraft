package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.function.Predicate;

final class ServantSkills {
    private static final DecoyEggSkill DECOY_EGG = new DecoyEggSkill();
    private static final GoldenEggSkill GOLDEN_EGG = new GoldenEggSkill();
    private static final ServantSkill[] SKILLS = {new EggLayerSkill(), DECOY_EGG, GOLDEN_EGG};

    private ServantSkills() {}

    static void activateDecoyEgg(EntityPlayerMP owner) {
        DECOY_EGG.activate(owner);
    }

    static void eatGoldenEgg(EntityPlayerMP owner) {
        GOLDEN_EGG.eat(owner);
    }

    static void onSecond(EntityCreature servant, EntityPlayerMP owner) {
        BestiaryProgress progress = BestiaryProgress.get(owner);
        ServantType type = ServantType.of(servant);
        if (progress == null || type == null) {
            return;
        }
        for (ServantSkill skill : SKILLS) {
            if (skill.servantType() == type) {
                int rank = skill.unlockedRank(progress);
                if (rank > 0) {
                    skill.onSecond(servant, owner, rank);
                }
            }
        }
    }

    @Nullable
    static EntityCreature nearest(EntityPlayerMP owner, ServantType type, int range) {
        EntityCreature nearest = null;
        double maxDistance = (double) range * range;
        for (EntityLiving servant : Servants.servantsOf(owner)) {
            if (servant instanceof EntityCreature && servant.world == owner.world && servant.isEntityAlive() && ServantType.of(servant) == type
                    && owner.world.getEntityByID(servant.getEntityId()) == servant) {
                double distance = servant.getDistanceSq(owner);
                if (distance <= maxDistance) {
                    maxDistance = distance;
                    nearest = (EntityCreature) servant;
                }
            }
        }
        return nearest;
    }

    static boolean canControl(EntityLiving target) {
        return target instanceof IMob && target.isEntityAlive() && target.isNonBoss()
                && BestiaryKills.requiredKills(EntityList.getKey(target)) != 2
                && !target.getEntityData().hasUniqueId(BestiaryKills.SERVANT_OWNER_TAG)
                && !CaveSpiderSkills.isHelper(target)
                && (!(target instanceof IEntityOwnable) || ((IEntityOwnable) target).getOwnerId() == null);
    }

    @Nullable
    static EntityCreature aimedServant(EntityPlayerMP owner, ServantType type) {
        double reach = owner.isCreative() ? 6 : 3;
        return (EntityCreature) aim(owner, reach, entity -> entity instanceof EntityCreature && entity.isEntityAlive()
                && ServantType.of(entity) == type && owner.getUniqueID().equals(Servants.ownerOf(entity))
                && Servants.servantsOf(owner).contains(entity));
    }

    @Nullable
    static Entity aim(EntityPlayerMP owner, double reach, Predicate<Entity> predicate) {
        Vec3d eye = owner.getPositionEyes(1);
        Vec3d end = eye.add(owner.getLook(1).scale(reach));
        WorldServer world = owner.getServerWorld();
        RayTraceResult block = world.rayTraceBlocks(eye, end, false, true, false);
        if (block != null) end = block.hitVec;
        double bestDistance = eye.squareDistanceTo(end);
        Entity best = null;
        AxisAlignedBB search = new AxisAlignedBB(eye.x, eye.y, eye.z, end.x, end.y, end.z).grow(1);
        for (Entity entity : world.getEntitiesWithinAABB(Entity.class, search, predicate::test)) {
            AxisAlignedBB bounds = entity.getEntityBoundingBox().grow(Math.max(.1, entity.getCollisionBorderSize()));
            RayTraceResult hit = bounds.calculateIntercept(eye, end);
            double distance = bounds.contains(eye) ? 0 : hit == null ? Double.POSITIVE_INFINITY : eye.squareDistanceTo(hit.hitVec);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = entity;
            }
        }
        return best;
    }

    static long durationTicks(int firstSeconds, int lastSeconds, int rank) {
        double step = ((double) lastSeconds - firstSeconds) / (SoulProgress.MAX_RANK - 1);
        return ParrotSkills.scale(Math.round(20 * (firstSeconds + step * (rank - 1))));
    }
}
