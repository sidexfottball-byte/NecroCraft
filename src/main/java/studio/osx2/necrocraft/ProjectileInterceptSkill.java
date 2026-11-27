package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class ProjectileInterceptSkill implements ServantSkill {
    private static final ProjectileInterceptSkill SKILL = new ProjectileInterceptSkill();
    private static final Map<Entity, Set<UUID>> ROLLED = new WeakHashMap<>();

    private ProjectileInterceptSkill() {}

    @Override
    public ServantType servantType() {
        return ServantType.SKELETON;
    }

    @Override
    public int slot() {
        return 1;
    }

    @SubscribeEvent
    public static void onSkeletonTick(LivingUpdateEvent event) {
        Entity entity = event.getEntityLiving();
        if (!(entity instanceof EntitySkeleton) || entity.world.isRemote || entity.ticksExisted % 2 != 0) {
            return;
        }
        EntitySkeleton skeleton = (EntitySkeleton) entity;
        EntityPlayerMP owner = SkeletonArrowSkills.ownerOf(skeleton);
        if (owner == null) {
            return;
        }
        BestiaryProgress progress = BestiaryProgress.get(owner);
        int rank = progress == null ? 0 : SKILL.unlockedRank(progress);
        if (rank == 0) {
            return;
        }

        WorldServer world = owner.getServerWorld();
        NecroCraftConfig.SkeletonSkills config = NecroCraftConfig.SKELETON_SKILLS;
        int chance = SkeletonArrowSkills.rankValue(config.interceptRankOneChance, config.interceptRankSixChance, rank);
        double radiusSq = (double) config.interceptRange * config.interceptRange;
        Vec3d eyes = skeleton.getPositionEyes(1);
        for (Entity projectile : world.getEntitiesWithinAABB(Entity.class, skeleton.getEntityBoundingBox().grow(config.interceptRange),
                shot -> shot.isEntityAlive() && shot.getDistanceSq(skeleton) <= radiusSq && hostileProjectile(shot))) {
            Set<UUID> alreadyRolled = ROLLED.get(projectile);
            if (alreadyRolled != null && alreadyRolled.contains(owner.getUniqueID())) {
                continue;
            }
            Vec3d point = SkeletonArrowSkills.middle(projectile);
            if (world.rayTraceBlocks(eyes, point, false, true, false) != null
                    || projectile instanceof EntityArrow && projectile.writeToNBT(new NBTTagCompound()).getBoolean("inGround")) {
                continue;
            }
            ROLLED.computeIfAbsent(projectile, ignored -> new HashSet<>()).add(owner.getUniqueID());
            if (skeleton.getRNG().nextInt(100) < chance) {
                projectile.setDead();
                skeleton.playSound(SoundEvents.ENTITY_SKELETON_SHOOT, 0.9F, 1.15F);
                SkeletonArrowSkills.trace(world, eyes, point);
            }
        }
    }

    private static boolean hostileProjectile(Entity entity) {
        Entity source = shooter(entity);
        return source instanceof IMob && !source.getEntityData().hasUniqueId(BestiaryKills.SERVANT_OWNER_TAG)
                && entity.motionX * entity.motionX + entity.motionY * entity.motionY + entity.motionZ * entity.motionZ > 0.0001;
    }

    @Nullable
    private static Entity shooter(Entity entity) {
        if (entity instanceof EntityArrow) {
            return ((EntityArrow) entity).shootingEntity;
        }
        if (entity instanceof EntityThrowable) {
            return ((EntityThrowable) entity).getThrower();
        }
        if (entity instanceof EntityFireball) {
            return ((EntityFireball) entity).shootingEntity;
        }
        return null;
    }

    static void clearSession() {
        ROLLED.clear();
    }
}
