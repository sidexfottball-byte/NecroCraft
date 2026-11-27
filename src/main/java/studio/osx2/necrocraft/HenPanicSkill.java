package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class HenPanicSkill implements ServantSkill {
    private static final HenPanicSkill SKILL = new HenPanicSkill();
    private static final Map<EntityLiving, Map<UUID, Long>> DISTRACTED = new WeakHashMap<>();

    private HenPanicSkill() {}

    @Override
    public ServantType servantType() {
        return ServantType.CHICKEN;
    }

    @Override
    public int slot() {
        return 2;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOwnerHurt(LivingDamageEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        Entity source = event.getSource().getTrueSource();
        if (!(victim instanceof EntityPlayerMP) || victim.world.isRemote || event.getAmount() <= 0
                || !(source instanceof IMob) || source.world != victim.world
                || source.getEntityData().hasUniqueId(BestiaryKills.SERVANT_OWNER_TAG)) {
            return;
        }
        EntityPlayerMP owner = (EntityPlayerMP) victim;
        BestiaryProgress progress = BestiaryProgress.get(owner);
        if (progress == null || !owner.isEntityAlive() || owner.isSpectator()) {
            return;
        }
        int rank = SKILL.unlockedRank(progress);
        long now = Servants.worldTime(owner);
        if (rank == 0 || now < progress.skillReadyAt(SKILL.servantType(), SKILL.slot())) {
            return;
        }
        NecroCraftConfig.HenPanic config = NecroCraftConfig.HEN_PANIC;
        EntityCreature hen = ServantSkills.nearest(owner, SKILL.servantType(), config.radius);
        if (hen == null) {
            return;
        }

        WorldServer world = owner.getServerWorld();
        double radiusSquared = (double) config.radius * config.radius;
        long until = world.getTotalWorldTime()
                + ServantSkills.durationTicks(config.rankOneDurationSeconds, config.rankSixDurationSeconds, rank);
        for (EntityLiving mob : world.getEntitiesWithinAABB(EntityLiving.class, hen.getEntityBoundingBox().grow(config.radius),
                target -> ServantSkills.canControl(target) && target.getDistanceSq(hen) <= radiusSquared)) {
            DISTRACTED.computeIfAbsent(mob, ignored -> new HashMap<>()).put(owner.getUniqueID(), until);
            dropTarget(mob, owner);
        }
        world.spawnParticle(EnumParticleTypes.ITEM_CRACK, hen.posX, hen.posY + hen.height * 0.5, hen.posZ,
                24, 0.65, 0.45, 0.65, 0.15, Item.getIdFromItem(Items.FEATHER), 0);
        progress.setSkillReadyAt(SKILL.servantType(), SKILL.slot(), now + 20L * config.cooldownSeconds);
    }

    @SubscribeEvent
    public static void preventRetargeting(LivingSetAttackTargetEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        EntityLivingBase target = event.getTarget();
        if (entity.world.isRemote || !(entity instanceof EntityLiving) || !(target instanceof EntityPlayerMP)) {
            return;
        }
        EntityLiving mob = (EntityLiving) entity;
        Map<UUID, Long> targets = DISTRACTED.get(mob);
        if (targets != null && targets.getOrDefault(target.getUniqueID(), 0L) > mob.world.getTotalWorldTime()
                && ServantSkills.canControl(mob)) {
            dropTarget(mob, target);
        }
    }

    @SubscribeEvent
    public static void expirePanic(LivingUpdateEvent event) {
        EntityLivingBase mob = event.getEntityLiving();
        if (mob.world.isRemote) {
            return;
        }
        Map<UUID, Long> targets = DISTRACTED.get(mob);
        if (targets != null) {
            long now = mob.world.getTotalWorldTime();
            targets.values().removeIf(until -> until <= now);
            if (targets.isEmpty()) {
                DISTRACTED.remove(mob);
            }
        }
    }

    private static void dropTarget(EntityLiving mob, EntityLivingBase owner) {
        if (mob.getAttackTarget() == owner) {
            mob.setAttackTarget(null);
            mob.getNavigator().clearPath();
        }
        if (mob.getRevengeTarget() == owner) {
            mob.setRevengeTarget(null);
        }
    }

    static void clearSession() {
        DISTRACTED.clear();
    }
}
