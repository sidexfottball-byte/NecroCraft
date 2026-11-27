package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class CaveSpiderSkills {
    private static final NecroCraftConfig.CaveSpiderSkills CONFIG = NecroCraftConfig.CAVE_SPIDER_SKILLS;
    private static final String VENOM = "necrocraft.cave_venom";
    private static final String HELPER = "necrocraft.cave_brood_until";
    private static final String HELPER_PARENT = "necrocraft.cave_brood_parent";
    private static final String PARALYSIS = "necrocraft.cave_paralysis_until";
    private static final Map<EntityCreature, FetchOrder> FETCH = new WeakHashMap<>();
    private static final Map<EntityLivingBase, VenomCharge> CHARGES = new WeakHashMap<>();
    private static final FetchSkill FETCH_SKILL = new FetchSkill();
    private static final VenomSkill VENOM_SKILL = new VenomSkill();
    private static final AntidoteSkill ANTIDOTE_SKILL = new AntidoteSkill();
    private static final ParalysisSkill PARALYSIS_SKILL = new ParalysisSkill();
    private static final NestSkill NEST_SKILL = new NestSkill();

    private CaveSpiderSkills() {}

    static void command(EntityPlayerMP owner, int slot) {
        switch (slot) {
            case 0: FETCH_SKILL.use(owner); break;
            case 2: ANTIDOTE_SKILL.use(owner); break;
            case 3: PARALYSIS_SKILL.use(owner); break;
            default: break;
        }
    }

    static boolean fetching(EntityCreature spider) {
        return spider instanceof EntityCaveSpider && FETCH.containsKey(spider);
    }

    static boolean isVenom(DamageSource source) {
        return VENOM.equals(source.getDamageType());
    }

    static boolean isHelper(Entity entity) {
        return entity instanceof EntityCaveSpider && entity.getEntityData().hasKey(HELPER);
    }

    @Nullable
    private static EntityPlayerMP ownerOf(EntityCaveSpider spider) {
        UUID ownerId = Servants.ownerOf(spider);
        if (ownerId == null) return null;
        EntityPlayer owner = spider.world.getPlayerEntityByUUID(ownerId);
        return owner instanceof EntityPlayerMP && owner.isEntityAlive() && !owner.isSpectator()
                && Servants.servantsOf((EntityPlayerMP) owner).contains(spider) ? (EntityPlayerMP) owner : null;
    }

    private static boolean hostile(EntityLivingBase target) {
        return target instanceof IMob && ServantAi.isAttackable(target);
    }

    private static double scale(int first, int last, int rank) {
        return ParrotSkills.scale(first + (last - first) * (rank - 1) / (double) (SoulProgress.MAX_RANK - 1));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBite(LivingDamageEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        Entity attacker = event.getSource().getTrueSource();
        if (!victim.world.isRemote && attacker instanceof EntityCaveSpider && !isVenom(event.getSource())
                && event.getAmount() > 0 && hostile(victim)) {
            VENOM_SKILL.arm((EntityCaveSpider) attacker, victim);
        }
    }

    @SubscribeEvent
    public static void onUpdate(LivingUpdateEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        if (entity.world.isRemote || !entity.isEntityAlive()) return;
        long now = entity.world.getTotalWorldTime();
        if (entity instanceof EntityCaveSpider) {
            EntityCaveSpider spider = (EntityCaveSpider) entity;
            if (isHelper(spider)) NestSkill.tick(spider, now);
            else if (fetching(spider)) FetchSkill.tick(spider, now);
        }
        VenomCharge charge = CHARGES.get(entity);
        if (charge != null && now >= charge.time) {
            CHARGES.remove(entity);
            VENOM_SKILL.burst(entity, charge);
        }
        if (isParalyzed(entity)) {
            double speed = Math.hypot(entity.motionX, entity.motionZ);
            if (speed > .28) {
                entity.motionX *= .28 / speed;
                entity.motionZ *= .28 / speed;
            }
        }
    }

    @SubscribeEvent
    public static void onJump(LivingJumpEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        if (!entity.world.isRemote && isParalyzed(entity)) entity.motionY = Math.min(0, entity.motionY);
    }

    private static boolean isParalyzed(EntityLivingBase entity) {
        return entity.getEntityData().getLong(PARALYSIS) > entity.world.getTotalWorldTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        EntityLivingBase victim = event.getEntityLiving();
        if (victim.world.isRemote) return;
        CHARGES.remove(victim);
        if (isVenom(event.getSource()) && event.getSource().getTrueSource() instanceof EntityCaveSpider) {
            NEST_SKILL.spawn((EntityCaveSpider) event.getSource().getTrueSource(), victim);
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (isHelper(event.getEntityLiving())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onExperience(LivingExperienceDropEvent event) {
        if (isHelper(event.getEntityLiving())) event.setDroppedExperience(0);
    }

    private abstract static class Skill implements ServantSkill {
        private final int slot;

        Skill(int slot) { this.slot = slot; }

        @Override public final ServantType servantType() { return ServantType.CAVE_SPIDER; }

        @Override public final int slot() { return slot; }

        final int readyRank(EntityPlayerMP owner) {
            BestiaryProgress progress = BestiaryProgress.get(owner);
            return progress == null || !owner.isEntityAlive() || owner.isSpectator()
                    || !ParrotSkills.isCopy() && progress.skillReadyAt(servantType(), slot) > owner.world.getTotalWorldTime()
                    ? 0 : unlockedRank(progress);
        }

        final void startCooldown(EntityPlayerMP owner, int seconds) {
            BestiaryProgress progress = BestiaryProgress.get(owner);
            if (progress != null && !ParrotSkills.isCopy()) {
                progress.setSkillReadyAt(servantType(), slot, owner.world.getTotalWorldTime() + 20L * seconds);
            }
        }
    }

    private static final class FetchSkill extends Skill {
        FetchSkill() { super(0); }

        boolean use(EntityPlayerMP owner) {
            int rank = readyRank(owner);
            if (rank == 0) return false;
            int reach = (int) Math.round(scale(CONFIG.fetchMinRange, CONFIG.fetchMaxRange, rank));
            EntityCreature spider = ServantSkills.nearest(owner, servantType(), reach);
            if (spider == null || fetching(spider)) return false;
            Entity item = ServantSkills.aim(owner, reach, entity -> entity instanceof EntityItem && entity.isEntityAlive()
                    && FETCH.values().stream().noneMatch(order -> order.item == entity));
            if (!(item instanceof EntityItem)) return false;
            spider.setAttackTarget(null);
            spider.getNavigator().clearPath();
            FETCH.put(spider, new FetchOrder((EntityItem) item, owner.world.getTotalWorldTime() + 20L * CONFIG.fetchTimeoutSeconds));
            ParrotSkills.record(owner, spider, () -> use(owner));
            return true;
        }

        static void tick(EntityCaveSpider spider, long now) {
            FetchOrder order = FETCH.get(spider);
            EntityPlayerMP owner = ownerOf(spider);
            EntityItem item = order.item;
            if (now >= order.expires || owner == null || !item.isEntityAlive()
                    || spider.world.getEntityByID(item.getEntityId()) != item || spider.getLeashed()) {
                finish(spider);
                return;
            }
            if (!order.carrying && spider.getDistanceSq(item) <= 1.15) {
                order.carrying = true;
                spider.getNavigator().clearPath();
            }
            if (order.carrying) {
                item.setPickupDelay(8);
                item.setPosition(spider.posX, spider.posY + .25, spider.posZ);
                item.motionX = item.motionY = item.motionZ = 0;
                if (spider.getDistanceSq(owner) <= 2.25) {
                    item.setNoPickupDelay();
                    finish(spider);
                    return;
                }
            }
            if (spider.ticksExisted % 5 == 0) {
                Entity destination = order.carrying ? owner : item;
                spider.getNavigator().tryMoveToXYZ(destination.posX, destination.posY, destination.posZ, 1.25);
            }
        }

        private static void finish(EntityCaveSpider spider) {
            FETCH.remove(spider);
            spider.getNavigator().clearPath();
        }
    }

    private static final class FetchOrder {
        final EntityItem item;
        final long expires;
        boolean carrying;

        FetchOrder(EntityItem item, long expires) {
            this.item = item;
            this.expires = expires;
        }
    }

    private static final class VenomSkill extends Skill {
        VenomSkill() { super(1); }

        void arm(EntityCaveSpider spider, EntityLivingBase victim) {
            EntityPlayerMP owner = ownerOf(spider);
            if (owner == null || CHARGES.containsKey(victim)) return;
            int rank = readyRank(owner);
            if (rank == 0) return;
            CHARGES.put(victim, new VenomCharge(spider.getUniqueID(),
                    victim.world.getTotalWorldTime() + 20L * CONFIG.venomDelaySeconds,
                    scale(CONFIG.venomMinRadius, CONFIG.venomMaxRadius, rank)));
            startCooldown(owner, CONFIG.venomCooldownSeconds);
        }

        void burst(EntityLivingBase center, VenomCharge charge) {
            WorldServer world = (WorldServer) center.world;
            Entity source = world.getEntityFromUuid(charge.spider);
            if (!(source instanceof EntityCaveSpider) || !source.isEntityAlive()
                    || ownerOf((EntityCaveSpider) source) == null) return;
            double radius = charge.radius;
            world.spawnParticle(EnumParticleTypes.SLIME, center.posX, center.posY + center.height * .5, center.posZ,
                    28, radius * .45, .25, radius * .45, .07);
            DamageSource venom = new EntityDamageSource(VENOM, source).setMagicDamage();
            for (EntityLiving target : world.getEntitiesWithinAABB(EntityLiving.class, center.getEntityBoundingBox().grow(radius),
                    candidate -> hostile(candidate) && center.getDistanceSq(candidate) <= radius * radius)) {
                target.addPotionEffect(new PotionEffect(MobEffects.POISON, 20 * CONFIG.venomPoisonSeconds));
                if (CONFIG.venomDamage > 0) target.attackEntityFrom(venom, (float) CONFIG.venomDamage);
            }
        }
    }

    private static final class VenomCharge {
        final UUID spider;
        final long time;
        final double radius;

        VenomCharge(UUID spider, long time, double radius) {
            this.spider = spider;
            this.time = time;
            this.radius = radius;
        }
    }

    private static final class AntidoteSkill extends Skill {
        AntidoteSkill() { super(2); }

        boolean use(EntityPlayerMP owner) {
            int rank = readyRank(owner);
            if (rank == 0 || !owner.isPotionActive(MobEffects.POISON)) return false;
            EntityCreature spider = ServantSkills.nearest(owner, servantType(), CONFIG.antidoteRange);
            if (spider == null) return false;
            owner.removePotionEffect(MobEffects.POISON);
            int ticks = (int) ServantSkills.durationTicks(CONFIG.antidoteMinSeconds, CONFIG.antidoteMaxSeconds, rank);
            owner.addPotionEffect(new PotionEffect(MobEffects.REGENERATION, ticks));
            startCooldown(owner, CONFIG.antidoteCooldownSeconds);
            ParrotSkills.record(owner, spider, () -> use(owner));
            return true;
        }
    }

    private static final class ParalysisSkill extends Skill {
        ParalysisSkill() { super(3); }

        boolean use(EntityPlayerMP owner) {
            int rank = readyRank(owner);
            if (rank == 0) return false;
            EntityCreature spider = ServantSkills.nearest(owner, servantType(), CONFIG.paralysisRange);
            if (spider == null) return false;
            Entity target = ServantSkills.aim(owner, CONFIG.paralysisRange, entity -> eligible(entity, spider));
            if (target == null) target = spider.getAttackTarget();
            if (!eligible(target, spider)) return false;
            long ticks = ServantSkills.durationTicks(CONFIG.paralysisMinSeconds, CONFIG.paralysisMaxSeconds, rank);
            target.getEntityData().setLong(PARALYSIS, owner.world.getTotalWorldTime() + ticks);
            startCooldown(owner, CONFIG.paralysisCooldownSeconds);
            ParrotSkills.record(owner, spider, () -> use(owner));
            return true;
        }

        private boolean eligible(@Nullable Entity target, EntityCreature spider) {
            return target instanceof EntityLiving && ServantSkills.canControl((EntityLiving) target)
                    && ((EntityLiving) target).isPotionActive(MobEffects.POISON)
                    && spider.getDistanceSq(target) <= CONFIG.paralysisRange * (double) CONFIG.paralysisRange;
        }
    }

    private static final class NestSkill extends Skill {
        NestSkill() { super(4); }

        void spawn(EntityCaveSpider parent, EntityLivingBase victim) {
            EntityPlayerMP owner = ownerOf(parent);
            if (owner == null) return;
            int rank = readyRank(owner);
            if (rank == 0) return;
            int count = (int) Math.round(scale(CONFIG.nestMinSpiders, CONFIG.nestMaxSpiders, rank));
            WorldServer world = (WorldServer) parent.world;
            boolean spawned = false;
            for (int i = 0; i < count; i++) {
                double angle = i * Math.PI * 2 / count;
                EntityCaveSpider spider = new EntityCaveSpider(world);
                spider.setPosition(victim.posX + Math.cos(angle) * .7, victim.posY + .05, victim.posZ + Math.sin(angle) * .7);
                if (!world.getCollisionBoxes(spider, spider.getEntityBoundingBox()).isEmpty()) continue;
                spider.getEntityData().setLong(HELPER, world.getTotalWorldTime() + 20L * CONFIG.nestLifetimeSeconds);
                spider.getEntityData().setUniqueId(HELPER_PARENT, parent.getUniqueID());
                for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(spider.targetTasks.taskEntries)) {
                    spider.targetTasks.removeTask(task.action);
                }
                spawned |= world.spawnEntity(spider);
            }
            if (spawned) startCooldown(owner, CONFIG.nestCooldownSeconds);
        }

        static void tick(EntityCaveSpider spider, long now) {
            WorldServer world = (WorldServer) spider.world;
            Entity parent = world.getEntityFromUuid(spider.getEntityData().getUniqueId(HELPER_PARENT));
            if (now >= spider.getEntityData().getLong(HELPER) || !(parent instanceof EntityCaveSpider)
                    || !parent.isEntityAlive() || ownerOf((EntityCaveSpider) parent) == null) {
                spider.setDead();
                return;
            }
            if (spider.ticksExisted == 1) {
                // Vanilla target tasks are recreated when an entity is loaded from a chunk.
                for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(spider.targetTasks.taskEntries)) {
                    spider.targetTasks.removeTask(task.action);
                }
            }
            EntityLivingBase target = spider.getAttackTarget();
            if (spider.ticksExisted % 5 == 0 && (target == null || !hostile(target))) {
                EntityLiving closest = null;
                double distance = 12 * 12;
                for (EntityLiving enemy : world.getEntitiesWithinAABB(EntityLiving.class, spider.getEntityBoundingBox().grow(12),
                        CaveSpiderSkills::hostile)) {
                    double candidate = spider.getDistanceSq(enemy);
                    if (candidate < distance) {
                        closest = enemy;
                        distance = candidate;
                    }
                }
                spider.setAttackTarget(closest);
            }
        }
    }
}
