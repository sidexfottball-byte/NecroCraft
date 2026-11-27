package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class HallucinationSkill implements MooshroomSkill {
    private static final Map<EntityLiving, Confusion> AFFECTED = new WeakHashMap<>();

    @Override
    public int slot() { return 2; }

    @Override
    public int cooldownSeconds() { return MooshroomSkills.CONFIG.hallucinationCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityMooshroom cow, int rank) {
        NecroCraftConfig.MooshroomSkills config = MooshroomSkills.CONFIG;
        double radius = ParrotSkills.scale((double) config.hallucinationRadius);
        List<EntityLiving> enemies = cow.world.getEntitiesWithinAABB(EntityLiving.class, cow.getEntityBoundingBox().grow(radius),
                mob -> ServantSkills.canControl(mob) && !mob.isAIDisabled() && mob.getDistanceSq(cow) <= radius * radius
                        && cow.getEntitySenses().canSee(mob));
        if (enemies.size() < 2) {
            MooshroomSkills.status(owner, "need_pair");
            return false;
        }
        enemies.sort(Comparator.comparingDouble(mob -> mob.getDistanceSq(cow)));
        int limit = (int) Math.round(atRank(config.hallucinationFirstTargets, config.hallucinationLastTargets, rank));
        long until = cow.world.getTotalWorldTime() + ParrotSkills.scale(20L * config.hallucinationDuration);
        for (int i = 0; i < Math.min(limit, enemies.size()); i++) {
            EntityLiving subject = enemies.get(i);
            EntityLiving other = enemies.stream().filter(mob -> mob != subject)
                    .min(Comparator.comparingDouble(mob -> mob.getDistanceSq(subject))).get();
            Confusion old = AFFECTED.get(subject);
            EntityLivingBase previous = old == null ? subject.getAttackTarget() : old.previous;
            AFFECTED.put(subject, new Confusion(other, previous, until));
            subject.getNavigator().clearPath();
            subject.setAttackTarget(other);
            spores(subject);
        }
        cow.playSound(SoundEvents.BLOCK_NOTE_CHIME, 1, .72F);
        return true;
    }

    @SubscribeEvent
    public static void tick(LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntityLiving) || event.getEntity().world.isRemote) return;
        EntityLiving subject = (EntityLiving) event.getEntityLiving();
        Confusion confusion = AFFECTED.get(subject);
        if (confusion == null) return;
        if (!confusion.active(subject)) {
            AFFECTED.remove(subject);
            if (subject.getAttackTarget() == confusion.opponent) {
                EntityLivingBase previous = confusion.previous;
                subject.setAttackTarget(previous != null && previous.isEntityAlive() && previous.world == subject.world ? previous : null);
                subject.getNavigator().clearPath();
            }
            return;
        }
        if (CreeperControl.suppressed(subject)) return;
        if (subject.getAttackTarget() != confusion.opponent) subject.setAttackTarget(confusion.opponent);
        if (subject.ticksExisted % 10 == 0) {
            if (subject.getNavigator().noPath() && subject.getDistanceSq(confusion.opponent) > 4) {
                subject.getNavigator().tryMoveToEntityLiving(confusion.opponent, 1);
            }
            spores(subject);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void retainTarget(LivingSetAttackTargetEvent event) {
        if (!(event.getEntityLiving() instanceof EntityLiving) || event.getEntity().world.isRemote) return;
        EntityLiving subject = (EntityLiving) event.getEntityLiving();
        Confusion confusion = AFFECTED.get(subject);
        if (confusion != null && !CreeperControl.suppressed(subject) && event.getTarget() != confusion.opponent
                && subject.getAttackTarget() != confusion.opponent && confusion.active(subject)) {
            subject.setAttackTarget(confusion.opponent);
        }
    }

    @SubscribeEvent
    public static void containExplosion(ExplosionEvent.Detonate event) {
        EntityLivingBase source = event.getExplosion().getExplosivePlacedBy();
        if (!(source instanceof EntityCreeper)) return;
        Confusion confusion = AFFECTED.get(source);
        if (confusion != null && source.world.getTotalWorldTime() < confusion.until) event.getAffectedBlocks().clear();
    }

    @SubscribeEvent
    public static void purgeRemoved(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.world.isRemote) {
            AFFECTED.keySet().removeIf(mob -> mob.world == event.world
                    && (!mob.isEntityAlive() || event.world.getEntityByID(mob.getEntityId()) != mob));
        }
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) AFFECTED.keySet().removeIf(mob -> mob.world == event.getWorld());
    }

    private static void spores(EntityLiving mob) {
        ((WorldServer) mob.world).spawnParticle(EnumParticleTypes.SPELL_WITCH,
                mob.posX, mob.posY + mob.height + .1, mob.posZ, 9, .27, .14, .27, .02);
    }

    static void clearSession() { AFFECTED.clear(); }

    private static final class Confusion {
        final EntityLiving opponent;
        final EntityLivingBase previous;
        final long until;

        Confusion(EntityLiving opponent, EntityLivingBase previous, long until) {
            this.opponent = opponent;
            this.previous = previous;
            this.until = until;
        }

        boolean active(EntityLiving subject) {
            return ServantSkills.canControl(subject) && !subject.isAIDisabled() && subject.world == opponent.world
                    && ServantSkills.canControl(opponent) && subject.world.getTotalWorldTime() < until
                    && subject.world.getEntityByID(opponent.getEntityId()) == opponent;
        }
    }
}
