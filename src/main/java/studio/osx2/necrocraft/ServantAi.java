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
    private static final int[] LANDING_HEIGHTS = {0, -1, 1, -2, 2, -3, 3};
    private static final double SPEED = 1.1;

    private ServantAi() {}

    static void install(EntityCreature servant) {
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
        servant.tasks.addTask(0, new EntityAISwimming(servant));
        if (servant instanceof EntityZombie) {
            servant.tasks.addTask(1, new EntityAIZombieAttack((EntityZombie) servant, SPEED, true));
        } else if (servant instanceof EntitySkeleton) {
            servant.tasks.addTask(1, new EntityAIAttackRangedBow<>((EntitySkeleton) servant, 1.0, 20, 15.0F));
        } else if (servant instanceof net.minecraft.entity.monster.EntitySpider) {
            servant.tasks.addTask(1, new EntityAIAttackMelee(servant, SPEED, true) {
                @Override
                public boolean shouldExecute() { return !servant.isBeingRidden() && super.shouldExecute(); }

                @Override
                public boolean shouldContinueExecuting() { return !servant.isBeingRidden() && super.shouldContinueExecuting(); }
            });
        }
        servant.tasks.addTask(2, new FollowOwner(servant));
        servant.setNoAI(false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOwnerHit(LivingDamageEvent event) {
        EntityLivingBase target = event.getEntityLiving();
        Entity source = event.getSource().getTrueSource();
        if (!(source instanceof EntityPlayerMP) || target.world.isRemote || event.getAmount() <= 0
                || !isAttackable(target)) {
            return;
        }
        EntityPlayerMP owner = (EntityPlayerMP) source;
        WorldServer world = owner.getServerWorld();
        if (!owner.isEntityAlive() || owner.isSpectator() || target.world != world) {
            return;
        }
        int echoRange = ParrotSkills.consumeOrder(owner);
        for (EntityCreature servant : Servants.servantsOf(owner)) {
            if ((servant instanceof EntityZombie || servant instanceof EntitySkeleton || servant instanceof net.minecraft.entity.monster.EntitySpider)
                    && servant.isEntityAlive() && servant.world == world && !ZombieSkills.isBusy(servant)
                    && !CaveSpiderSkills.fetching(servant)
                    && world.getEntityFromUuid(servant.getUniqueID()) == servant
                    && (echoRange == 0 || servant.getDistanceSq(owner) <= (double) echoRange * echoRange)) {
                ParrotSkills.setOrderRange(servant, echoRange);
                if (servant.getAttackTarget() != target) {
                    servant.getNavigator().clearPath();
                    servant.setAttackTarget(target);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServantTick(LivingUpdateEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        if (!(entity instanceof EntityCreature) || entity.world.isRemote || !entity.isEntityAlive()) {
            return;
        }
        UUID ownerId = Servants.ownerOf(entity);
        if (ownerId == null) {
            return;
        }
        EntityCreature servant = (EntityCreature) entity;
        WorldServer world = (WorldServer) servant.world;
        EntityPlayer owner = liveOwner(servant, ownerId);
        if (servant instanceof EntityZombie && ZombieSkills.onZombieTick((EntityZombie) servant,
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
        if (target != null && (owner == null || tooFar || !isAttackable(target) || target.world != world
                || world.getEntityFromUuid(target.getUniqueID()) != target)) {
            clearAttack(servant);
        }
        if (tooFar && !CaveSpiderSkills.fetching(servant) && canFollow(servant) && servant.ticksExisted % 10 == 0) {
            teleportNearOwner(world, servant, owner);
        }
        if (owner instanceof EntityPlayerMP && servant.ticksExisted % 20 == 0) {
            ServantSkills.onSecond(servant, (EntityPlayerMP) owner);
        }
    }

    @SubscribeEvent
    public static void protectAllies(LivingAttackEvent event) {
        Entity source = event.getSource().getTrueSource();
        if (event.getEntityLiving().world.isRemote || !(source instanceof EntityCreature)) {
            return;
        }
        EntityCreature servant = (EntityCreature) source;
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
                || target != servant.getAttackTarget() && !skeletonProjectile && !sheepSpark && !creeperBlast && !queenLeap && !caveVenom)) {
            event.setCanceled(true);
        }
    }

    static boolean isAttackable(EntityLivingBase target) {
        return target instanceof EntityLiving && target.isEntityAlive()
                && !target.getEntityData().hasUniqueId(BestiaryKills.SERVANT_OWNER_TAG) && !CaveSpiderSkills.isHelper(target)
                && (!(target instanceof EntityTameable) || !((EntityTameable) target).isTamed())
                && (!(target instanceof AbstractHorse) || !((AbstractHorse) target).isTame())
                && (!(target instanceof IEntityOwnable) || ((IEntityOwnable) target).getOwnerId() == null);
    }

    private static void clearAttack(EntityCreature servant) {
        servant.setAttackTarget(null);
        servant.getNavigator().clearPath();
    }

    @Nullable
    private static EntityPlayer liveOwner(EntityCreature servant, UUID ownerId) {
        EntityPlayer owner = servant.world.getPlayerEntityByUUID(ownerId);
        return owner != null && owner.isEntityAlive() && !owner.isSpectator() ? owner : null;
    }

    private static boolean canFollow(EntityCreature servant) {
        return !servant.getLeashed() && !servant.isRiding() && !servant.isBeingRidden();
    }

    private static void teleportNearOwner(WorldServer world, EntityCreature servant, EntityPlayer owner) {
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
                    if (safeGround(world, landing) && Servants.hasRoom(servant, world, bounds)) {
                        servant.setPositionAndUpdate(x, y, z);
                        servant.fallDistance = 0;
                        servant.motionX = servant.motionY = servant.motionZ = 0;
                        servant.getNavigator().clearPath();
                        return;
                    }
                }
            }
        }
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
        private final EntityCreature servant;
        private EntityPlayer owner;
        private int repath;

        FollowOwner(EntityCreature servant) {
            this.servant = servant;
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
            return owner != null && owner.isEntityAlive() && !owner.isSpectator() && owner.world == servant.world
                    && servant.getAttackTarget() == null && canFollow(servant)
                    && !ZombieSkills.isBusy(servant) && !CowSkills.stationary(servant)
                    && !PigSkills.busy(servant) && !CreeperSkills.busy(servant) && !CaveSpiderSkills.fetching(servant);
        }

        @Override
        public void startExecuting() {
            repath = 0;
        }

        @Override
        public void updateTask() {
            servant.getLookHelper().setLookPositionWithEntity(owner, 10, servant.getVerticalFaceSpeed());
            if (--repath <= 0) {
                repath = 10;
                servant.getNavigator().tryMoveToEntityLiving(owner, SPEED);
            }
        }

        @Override
        public void resetTask() {
            owner = null;
            servant.getNavigator().clearPath();
        }
    }
}
