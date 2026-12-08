package studio.osx2.necrocraft;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIAttackRangedBow;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.ai.EntityAIZombieAttack;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class ServantAi {
    private static final int FOLLOW_DISTANCE = 24;
    private static final int EXCHANGE_HOLD_TICKS = 5 * 20;
    private static final String EXCHANGE_HOLD = "necrocraft.exchange_hold_until";
    private static final String STAY = "NecroStayHere";
    private static final int[] LANDING_HEIGHTS = {0, -1, 1, -2, 2, -3, 3};
    private static final double SPEED = 1.1;

    private ServantAi() {}

    static void install(EntityLiving servant) {
        ServantType type = ServantType.of(servant);
        if (type == null) return;
        if (servant instanceof EntitySkeleton && servant.getHeldItemMainhand().isEmpty()) {
            servant.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        }
        for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(servant.tasks.taskEntries)) {
            servant.tasks.removeTask(task.action);
        }
        for (EntityAITasks.EntityAITaskEntry task : new ArrayList<>(servant.targetTasks.taskEntries)) {
            servant.targetTasks.removeTask(task.action);
        }
        clearAttack(servant);
        if (SpiderFieldGuide.of(type.body())!=null) {
            servant.tasks.addTask(0,new EntityAISwimming(servant));
        } else if (!type.legacyAi) {
            VanillaServantBehavior.install(servant);
        } else {
            installLegacyCombat(servant);
        }
        servant.tasks.addTask(2, new FollowOwner(servant, type.legacyAi || SpiderFieldGuide.of(type.body())!=null));
        if (servant instanceof EntityThief) ((EntityThief) servant).servantTasks();
        if (servant instanceof EntityIgris) ((EntityIgris) servant).servantTasks();
        if (servant instanceof EntityBellion) ((EntityBellion) servant).servantTasks();
        if (servant instanceof EntityGoblinGatherer) ((EntityGoblinGatherer) servant).servantTasks();
        if (servant instanceof EntityHammerSpider) ((EntityHammerSpider) servant).servantTasks();
        if (servant instanceof EntityShieldbearerSpider) ((EntityShieldbearerSpider) servant).servantTasks();
        if (servant instanceof EntityHookSpider) ((EntityHookSpider) servant).servantTasks();
        if (servant instanceof EntityDrillSpider) ((EntityDrillSpider) servant).servantTasks();
        if (servant instanceof EntityBoulderSpider) ((EntityBoulderSpider) servant).servantTasks();
        servant.setNoAI(false);
    }

    private static void installLegacyCombat(EntityLiving servant) {
        servant.tasks.addTask(0, new EntityAISwimming(servant));
        if (servant instanceof EntityZombie) {
            servant.tasks.addTask(1, new EntityAIZombieAttack((EntityZombie) servant, SPEED, true));
        } else if (servant instanceof EntitySkeleton) {
            if(servant.getHeldItemMainhand().getItem() instanceof net.minecraft.item.ItemSword)
                servant.tasks.addTask(1,new EntityAIAttackMelee((EntityCreature)servant,SPEED,true));
            else servant.tasks.addTask(1, new EntityAIAttackRangedBow<>((EntitySkeleton) servant, 1.0, 20, 15.0F));
        } else if (servant instanceof net.minecraft.entity.monster.EntitySpider) {
            servant.tasks.addTask(1, new EntityAIAttackMelee((EntityCreature) servant, SPEED, true) {
                @Override
                public boolean shouldExecute() { return !servant.isBeingRidden() && super.shouldExecute(); }

                @Override
                public boolean shouldContinueExecuting() { return !servant.isBeingRidden() && super.shouldContinueExecuting(); }
            });
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOwnerHit(LivingDamageEvent event) {
        EntityLivingBase target = event.getEntityLiving();
        Entity source = event.getSource().getTrueSource();
        if (target.world.isRemote || event.getAmount() <= 0) return;
        if (target instanceof EntityPlayerMP && source instanceof EntityLivingBase
                && isAttackable((EntityLivingBase) source)) {
            EntityPlayerMP owner = (EntityPlayerMP) target;
            WorldServer world = owner.getServerWorld();
            ZombieSquad.marked(owner,(EntityLivingBase)source,0);
            if(!(source instanceof IMob)) return;
            for (EntityLiving servant : Servants.servantsOf(owner)) {
                if(ZombieSquad.coordinated(servant)) continue;
                ServantType type = ServantType.of(servant);
                if (type != null && !type.legacyAi && servant.getAttackTarget() == null
                        && servant.getDistanceSq(owner) <= 16 * 16 && canOrder(world, servant, type)) {
                    orderCombat(servant,type,(EntityLivingBase)source);
                }
            }
            return;
        }
        if (!(source instanceof EntityPlayerMP) || !isAttackable(target)) {
            return;
        }
        EntityPlayerMP owner = (EntityPlayerMP) source;
        WorldServer world = owner.getServerWorld();
        if (!owner.isEntityAlive() || owner.isSpectator() || target.world != world) {
            return;
        }
        int echoRange = ParrotSkills.consumeOrder(owner);
        ZombieSquad.marked(owner,target,echoRange);
        for (EntityLiving servant : Servants.servantsOf(owner)) {
            if(ZombieSquad.coordinated(servant)) continue;
            ServantType type = ServantType.of(servant);
            if (!canOrder(world, servant, type) || echoRange != 0 && servant.getDistanceSq(owner) > (double) echoRange * echoRange) {
                continue;
            }
            ParrotSkills.setOrderRange(servant, echoRange);
            orderCombat(servant,type,target);
        }
    }

    private static void orderCombat(EntityLiving servant,ServantType type,EntityLivingBase target) {
        if(!type.legacyAi && SpiderFieldGuide.of(type.body())==null) {
            VanillaServantBehavior.order(servant,target);
        } else if(servant.getAttackTarget()!=target) {
            servant.getNavigator().clearPath();
            servant.setAttackTarget(target);
        }
    }

    static boolean canOrder(WorldServer world, EntityLiving servant, @Nullable ServantType type) {
        if (type == null || !servant.isEntityAlive() || servant.world != world || !PetOrders.takesCombatOrders(servant) || holdingAfterExchange(servant)
                || world.getEntityFromUuid(servant.getUniqueID()) != servant) {
            return false;
        }
        if (SpiderFieldGuide.of(type.body())!=null) return true;
        if (!type.legacyAi) return VanillaServantBehavior.canAttack(servant);
        return (servant instanceof EntityZombie || servant instanceof EntitySkeleton
                || servant instanceof net.minecraft.entity.monster.EntitySpider)
                && !ZombieSkills.isBusy((EntityCreature) servant) && !CaveSpiderSkills.fetching((EntityCreature) servant);
    }

    /**
     * The sun does not burn a shadow. Vanilla lights the undead after this event, so putting the fire out here leaves it no
     * tick to hurt. Real fire and lava still do.
     */
    private static void shade(EntityLiving servant) {
        if (!(servant instanceof EntityZombie || servant instanceof net.minecraft.entity.monster.AbstractSkeleton)) return;
        if (servant.isBurning() && servant.world.isDaytime()
                && servant.world.canSeeSky(new net.minecraft.util.math.BlockPos(servant.posX, servant.posY + servant.getEyeHeight(), servant.posZ))
                && !servant.world.isFlammableWithin(servant.getEntityBoundingBox())) servant.extinguish();
    }

    @SubscribeEvent
    public static void onServantTick(LivingUpdateEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        if (!(entity instanceof EntityLiving) || entity.world.isRemote || !entity.isEntityAlive()) {
            return;
        }
        UUID ownerId = Servants.ownerOf(entity);
        if (ownerId == null) {
            return;
        }
        EntityLiving servant = (EntityLiving) entity;
        shade(servant);
        ServantType type = ServantType.of(servant);
        if(ParrotSkills.scouting(servant)) return;
        boolean legacyAi = type.legacyAi;
        WorldServer world = (WorldServer) servant.world;
        EntityPlayer owner = liveOwner(servant, ownerId);
        if (type == ServantType.ZOMBIE && ZombieSkills.onZombieTick((EntityZombie) servant,
                owner instanceof EntityPlayerMP ? (EntityPlayerMP) owner : null)) {
            return;
        }
        if (servant instanceof EntityCow && (LivingWallSkill.tick((EntityCow) servant)
                || CowGrazingSkill.tick((EntityCow) servant))) {
            return;
        }
        if (servant instanceof EntityPig && PigSkills.tick((EntityPig) servant,
                owner instanceof EntityPlayerMP ? (EntityPlayerMP) owner : null)) {
            return;
        }
        if (servant instanceof EntityCreeper && CreeperSkills.tick((EntityCreeper) servant,
                owner instanceof EntityPlayerMP ? (EntityPlayerMP) owner : null)) {
            return;
        }
        EntityLivingBase target = servant.getAttackTarget();
        int allowedRange = target == null ? FOLLOW_DISTANCE : ParrotSkills.orderRange(servant, FOLLOW_DISTANCE);
        boolean tooFar = owner != null && servant.getDistanceSq(owner) > (double) allowedRange * allowedRange;
        if (target == null) ParrotSkills.setOrderRange(servant, 0);
        if (target != null && (owner == null || tooFar && PetOrders.order(servant)!=PetOrders.GUARD || !isAttackable(target) || target.world != world
                || world.getEntityFromUuid(target.getUniqueID()) != target)) {
            clearAttack(servant);
        }
        if (!legacyAi && SpiderFieldGuide.of(type.body())==null) VanillaServantBehavior.tick(servant, owner);
        if(owner!=null && !holdingAfterExchange(servant)) PetOrders.guard(servant);
        if (tooFar && (!legacyAi || !CaveSpiderSkills.fetching((EntityCreature) servant))
                && canFollow(servant) && servant.ticksExisted % 10 == 0) {
            teleportNearOwner(world, servant, owner, legacyAi, false);
        }
        if (legacyAi && owner instanceof EntityPlayerMP && servant.ticksExisted % 20 == 0) {
            ServantSkills.onSecond((EntityCreature) servant, (EntityPlayerMP) owner);
        }
    }

    @SubscribeEvent
    public static void protectAllies(LivingAttackEvent event) {
        Entity source = event.getSource().getTrueSource();
        if (event.getEntityLiving().world.isRemote || !(source instanceof EntityLiving)) {
            return;
        }
        EntityLiving servant = (EntityLiving) source;
        UUID owner = Servants.ownerOf(servant);
        EntityLivingBase target = event.getEntityLiving();
        boolean skeletonProjectile = servant instanceof EntitySkeleton && target instanceof IMob
                && (event.getSource().getImmediateSource() instanceof EntityArrow || RicochetArrowSkill.isRicochet(event.getSource()));
        boolean sheepSpark = servant instanceof EntitySheep && target instanceof EntityLiving
                && StaticWoolSkill.isSpark(event.getSource()) && ServantSkills.canControl((EntityLiving) target);
        boolean creeperBlast = CreeperSkills.isBlast(event.getSource()) && CreeperSkills.hostile(target);
        boolean queenLeap = servant instanceof EntitySpiderQueen && target instanceof IMob
                && QueenServantSkills.isLeap(event.getSource());
        boolean caveVenom = CaveSpiderSkills.isVenom(event.getSource()) && target instanceof IMob;
        if (CaveSpiderSkills.isHelper(servant) && (!(target instanceof IMob) || !isAttackable(target))) {
            event.setCanceled(true);
        }
        if (SpiderQueenEvents.isHelper(servant) && servant.getEntityData().hasUniqueId(BestiaryKills.SERVANT_OWNER_TAG)
                && !isAttackable(target)) {
            event.setCanceled(true);
        }
        if (owner != null && (!isAttackable(target)
                || target != servant.getAttackTarget() && !skeletonProjectile && !sheepSpark && !creeperBlast && !queenLeap && !caveVenom && !(NamedShadows.sweeping && target instanceof IMob))) {
            event.setCanceled(true);
        }
    }

    static boolean isAttackable(EntityLivingBase target) {
        return target instanceof EntityLiving && target.isEntityAlive()
                && !target.getEntityData().hasUniqueId(BestiaryKills.SERVANT_OWNER_TAG) && !CaveSpiderSkills.isHelper(target)
                // A trader of the tribe is left to their trade until they turn on someone.
                && (!(target instanceof EntityGoblinTrader) || ((EntityGoblinTrader) target).getAttackTarget() != null)
                && (!(target instanceof EntityTameable) || !((EntityTameable) target).isTamed())
                && (!(target instanceof AbstractHorse) || !((AbstractHorse) target).isTame())
                && (!(target instanceof IEntityOwnable) || ((IEntityOwnable) target).getOwnerId() == null);
    }

    private static void clearAttack(EntityLiving servant) {
        servant.setAttackTarget(null);
        servant.getNavigator().clearPath();
    }

    static void holdAfterExchange(EntityLiving servant) {
        servant.getEntityData().setLong(EXCHANGE_HOLD, servant.world.getTotalWorldTime() + EXCHANGE_HOLD_TICKS);
        stopMoving(servant);
    }

    static boolean stays(EntityLiving servant) { return servant.getEntityData().getBoolean(STAY); }

    static boolean toggleStay(EntityLiving servant) {
        boolean stay=!stays(servant);
        PetOrders.setOrder(servant,stay?PetOrders.STAY:PetOrders.FOLLOW);
        return stay;
    }

    static void setStay(EntityLiving servant,boolean stay) {
        servant.getEntityData().setBoolean(STAY,stay);
        stopMoving(servant);
    }

    private static void stopMoving(EntityLiving servant) {
        clearAttack(servant);
        ParrotSkills.setOrderRange(servant, 0);
        servant.motionX = servant.motionY = servant.motionZ = 0;
        servant.getMoveHelper().setMoveTo(servant.posX,servant.posY,servant.posZ,0);
        if (servant instanceof net.minecraft.entity.passive.EntitySquid) {
            ((net.minecraft.entity.passive.EntitySquid) servant).setMovementVector(0, 0, 0);
        }
    }

    private static boolean holdingAfterExchange(EntityLiving servant) {
        if (!servant.getEntityData().hasKey(EXCHANGE_HOLD)) return false;
        if (servant.world.getTotalWorldTime() < servant.getEntityData().getLong(EXCHANGE_HOLD)) return true;
        servant.getEntityData().removeTag(EXCHANGE_HOLD);
        return false;
    }

    @Nullable
    private static EntityPlayer liveOwner(EntityLiving servant, UUID ownerId) {
        EntityPlayer owner = servant.world.getPlayerEntityByUUID(ownerId);
        return owner != null && owner.isEntityAlive() && !owner.isSpectator() ? owner : null;
    }

    private static boolean canFollow(EntityLiving servant) {
        return !PetOrders.anchored(servant) && !ParrotSkills.scouting(servant) && !holdingAfterExchange(servant) && !servant.getLeashed() && !servant.isRiding() && !servant.isBeingRidden();
    }

    static boolean callNearOwner(WorldServer world, EntityLiving servant, EntityPlayerMP owner) {
        ServantType type = ServantType.of(servant);
        if (type == null || servant.getLeashed() || servant.isRiding() || servant.isBeingRidden()
                || ParrotSkills.scouting(servant)) return false;
        int order = PetOrders.order(servant);
        if (!teleportNearOwner(world, servant, owner, type.legacyAi, true)) return false;
        servant.getEntityData().removeTag(EXCHANGE_HOLD);
        PetOrders.setOrder(servant, order);
        stopMoving(servant);
        return true;
    }

    private static boolean teleportNearOwner(WorldServer world, EntityLiving servant, EntityPlayer owner, boolean legacyAi, boolean manual) {
        BlockPos center = new BlockPos(owner.posX, owner.getEntityBoundingBox().minY, owner.posZ);
        AxisAlignedBB original = servant.getEntityBoundingBox();
        for (int dy : LANDING_HEIGHTS) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (Math.abs(dx) < 2 && Math.abs(dz) < 2) {
                        continue;
                    }
                    BlockPos landing = center.add(dx, dy, dz);
                    double x = landing.getX() + 0.5;
                    double y = landing.getY();
                    double z = landing.getZ() + 0.5;
                    AxisAlignedBB bounds = original.offset(x - servant.posX, y - servant.posY, z - servant.posZ);
                    if (manual && (!world.isBlockLoaded(landing, false) || !world.isBlockModifiable(owner, landing)
                            || bounds.intersects(owner.getEntityBoundingBox()) || !world.checkNoEntityCollision(bounds, servant))) continue;
                    if (legacyAi ? safeGround(world, landing) && Servants.hasRoom(servant, world, bounds)
                            : VanillaServantBehavior.canLand(servant, world, landing, bounds)) {
                        servant.setPositionAndUpdate(x, y, z);
                        servant.fallDistance = 0;
                        servant.motionX = servant.motionY = servant.motionZ = 0;
                        servant.getNavigator().clearPath();
                        return true;
                    }
                }
            }
        }
        return false;
    }

    static boolean safeGround(WorldServer world, BlockPos landing) {
        BlockPos ground = landing.down();
        return world.isBlockLoaded(ground, false) && world.isSideSolid(ground, EnumFacing.UP, false)
                && world.getBlockState(ground).getBlock() != Blocks.MAGMA
                && safeBlock(world.getBlockState(landing).getBlock())
                && safeBlock(world.getBlockState(landing.up()).getBlock());
    }

    private static boolean safeBlock(Block block) {
        return block != Blocks.FIRE && block != Blocks.CACTUS && block != Blocks.PORTAL && block != Blocks.END_PORTAL;
    }

    private static final class FollowOwner extends EntityAIBase {
        private final EntityLiving servant;
        private final boolean legacyAi;
        private EntityPlayer owner;
        private int repath;

        FollowOwner(EntityLiving servant, boolean legacyAi) {
            this.servant = servant;
            this.legacyAi = legacyAi;
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            UUID ownerId = Servants.ownerOf(servant);
            owner = ownerId == null ? null : liveOwner(servant, ownerId);
            return canContinue() && servant.getDistanceSq(owner) > 25;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return canContinue() && servant.getDistanceSq(owner) > 9;
        }

        private boolean canContinue() {
            if (owner == null || !owner.isEntityAlive() || owner.isSpectator() || owner.world != servant.world
                    || servant.getAttackTarget() != null || !canFollow(servant)) return false;
            if (!legacyAi) return true;
            EntityCreature creature = (EntityCreature) servant;
            return !ZombieSkills.isBusy(creature) && !CowSkills.stationary(creature)
                    && !PigSkills.busy(creature) && !CreeperSkills.busy(creature) && !CaveSpiderSkills.fetching(creature);
        }

        @Override
        public void startExecuting() {
            repath = 0;
        }

        @Override
        public void updateTask() {
            if (!canContinue()) return;
            servant.getLookHelper().setLookPositionWithEntity(owner, 10, servant.getVerticalFaceSpeed());
            if (--repath <= 0) {
                repath = 10;
                if (legacyAi) servant.getNavigator().tryMoveToEntityLiving(owner, SPEED);
                else VanillaServantBehavior.follow(servant, owner, SPEED);
            }
        }

        @Override
        public void resetTask() {
            owner = null;
            servant.getNavigator().clearPath();
        }
    }
}
