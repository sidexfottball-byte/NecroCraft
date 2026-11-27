package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class SkeletonArrowSkills {
    private static final RopeArrowSkill ROPE = new RopeArrowSkill();
    private static final PinArrowSkill PIN = new PinArrowSkill();
    private static final WhistleArrowSkill WHISTLE = new WhistleArrowSkill();
    private static final RicochetArrowSkill RICOCHET = new RicochetArrowSkill();

    private SkeletonArrowSkills() {}

    static void activateRope(EntityPlayerMP player) {
        ROPE.activate(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onImpact(ProjectileImpactEvent.Arrow event) {
        EntityArrow arrow = event.getArrow();
        EntityPlayerMP owner = ownerOf(arrow.shootingEntity);
        if (owner == null || arrow.world.isRemote) {
            return;
        }
        Entity hit = event.getRayTraceResult().entityHit;
        if (hit instanceof EntityLivingBase && !ServantAi.isAttackable((EntityLivingBase) hit)) {
            arrow.setDead();
            event.setCanceled(true);
            return;
        }
        Vec3d point = event.getRayTraceResult().hitVec;
        if (point != null) {
            WHISTLE.onImpact(owner, point);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onArrowDamage(LivingDamageEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        Entity immediate = event.getSource().getImmediateSource();
        if (victim.world.isRemote || event.getAmount() <= 0 || !(immediate instanceof EntityArrow)) {
            return;
        }
        EntityArrow arrow = (EntityArrow) immediate;
        EntityPlayerMP owner = ownerOf(arrow.shootingEntity);
        if (owner != null && victim.world == owner.world) {
            PIN.onHit(owner, arrow, victim);
            RICOCHET.onHit(owner, (EntitySkeleton) arrow.shootingEntity, victim, event.getAmount());
        }
    }

    @Nullable
    static EntityPlayerMP ownerOf(@Nullable Entity entity) {
        if (!(entity instanceof EntitySkeleton) || !(entity.world instanceof WorldServer) || !entity.isEntityAlive()) {
            return null;
        }
        UUID id = Servants.ownerOf(entity);
        if (id == null || entity.world.getEntityByID(entity.getEntityId()) != entity) {
            return null;
        }
        EntityPlayerMP player = entity.getServer().getPlayerList().getPlayerByUUID(id);
        return player != null && player.isEntityAlive() && !player.isSpectator() && player.world == entity.world
                && Servants.servantsOf(player).contains(entity) ? player : null;
    }

    static int rankValue(int first, int last, int rank) {
        return (int) Math.round(rankScale(first, last, rank));
    }

    static double rankScale(int first, int last, int rank) {
        return first + ((double) last - first) * (rank - 1) / (SoulProgress.MAX_RANK - 1);
    }

    static Vec3d middle(Entity entity) {
        return new Vec3d(entity.posX, entity.posY + entity.height * 0.5, entity.posZ);
    }

    static void trace(WorldServer world, Vec3d from, Vec3d to) {
        Vec3d delta = to.subtract(from);
        for (int i = 1; i <= 5; i++) {
            Vec3d point = from.add(delta.scale(i / 5.0));
            world.spawnParticle(EnumParticleTypes.CRIT, false, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }
}
