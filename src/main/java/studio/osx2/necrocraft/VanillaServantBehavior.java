package studio.osx2.necrocraft;

import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIAttackRanged;
import net.minecraft.entity.ai.EntityAIAttackRangedBow;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIZombieAttack;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityEvoker;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntityIllusionIllager;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityPolarBear;
import net.minecraft.entity.monster.EntityShulker;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntitySnowman;
import net.minecraft.entity.monster.EntitySpellcasterIllager;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.monster.EntityVex;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.EntityZombieVillager;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.passive.EntityLlama;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityEvokerFangs;
import net.minecraft.entity.projectile.EntityLlamaSpit;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.entity.projectile.EntityShulkerBullet;
import net.minecraft.entity.projectile.EntitySmallFireball;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.PotionTypes;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.event.entity.living.ZombieEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import javax.annotation.Nullable;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;

/** Vanilla attack and movement forms that can be used without restoring wild targeting goals. */
@Mod.EventBusSubscriber(modid = NecroCraft.ID)
public final class VanillaServantBehavior {
    private static final String ORDER_TARGET = "NecroCraftVanillaOrderTarget";
    private static final String SERVANT_PROJECTILE = "NecroCraftVanillaServantProjectile";
    private static final double COMBAT_SPEED = 1.1;
    private static MethodHandle slimeDirection;
    private static boolean slimeSteeringBroken;

    private VanillaServantBehavior() {}

    static void configure(EntityLiving servant) {
        Item weapon = null;
        if (servant instanceof EntityStray || servant instanceof EntityIllusionIllager) weapon = Items.BOW;
        else if (servant instanceof EntityWitherSkeleton) weapon = Items.STONE_SWORD;
        else if (servant instanceof EntityPigZombie) weapon = Items.GOLDEN_SWORD;
        else if (servant instanceof EntityVex) weapon = Items.IRON_SWORD;
        else if (servant instanceof EntityVindicator) weapon = Items.IRON_AXE;
        if (weapon != null) {
            servant.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(weapon));
            servant.setDropChance(EntityEquipmentSlot.MAINHAND, 0);
        }
        if (servant instanceof EntityIronGolem) ((EntityIronGolem) servant).setPlayerCreated(true);
        if (servant instanceof EntityBat) ((EntityBat) servant).setIsBatHanging(false);
    }

    static void install(EntityLiving servant) {
        servant.getEntityData().removeTag(ORDER_TARGET);
        if (servant instanceof EntityCreature && !(servant instanceof EntityGuardian)
                && !(servant instanceof EntityShulker) && !(servant instanceof EntityVex)) {
            servant.tasks.addTask(0, new EntityAISwimming(servant));
        } else if (servant instanceof EntitySlime) {
            servant.tasks.addTask(0, new EntityAISwimming(servant));
        }

        if (servant instanceof EntityNecromancer) {
            ((EntityNecromancer) servant).markShadow();
            return; // Skill timing and pursuit are handled by the body, not the vanilla melee goal.
        }
        if (servant instanceof EntityMercenary) return; // it fights by its own trade
        if (!canAttack(servant)) return;
        EntityAIBase attack;
        if (servant instanceof EntityStray && !(servant.getHeldItemMainhand().getItem() instanceof net.minecraft.item.ItemSword)) {
            attack = new EntityAIAttackRangedBow<>((EntityStray) servant, 1, 20, 15);
        } else if (servant instanceof EntityIllusionIllager) {
            attack = new EntityAIAttackRangedBow<>((EntityIllusionIllager) servant, 1, 20, 15);
        } else if (servant instanceof EntityZombie) {
            attack = new EntityAIZombieAttack((EntityZombie) servant, COMBAT_SPEED, true);
        } else if (servant instanceof EntitySnowman) {
            attack = new EntityAIAttackRanged((EntitySnowman) servant, 1.25, 20, 10);
        } else if (servant instanceof EntityLlama) {
            attack = new EntityAIAttackRanged((EntityLlama) servant, 1.25, 40, 16);
        } else if (servant instanceof EntitySlime || servant instanceof EntityVex) {
            attack = new ContactAttack(servant);
        } else {
            Shot shot = Shot.of(servant);
            if (shot != null) attack = new RangedAttack(servant, shot);
            else if (servant instanceof EntityPolarBear) attack = new BearAttack((EntityPolarBear) servant);
            else attack = new EntityAIAttackMelee((EntityCreature) servant, COMBAT_SPEED, true);
        }
        servant.tasks.addTask(1, attack);
    }

    static boolean canAttack(EntityLiving servant) {
        if (servant instanceof EntityMercenary.Healer) return false;
        if (servant instanceof EntitySlime) {
            return servant instanceof EntityMagmaCube || !((EntitySlime) servant).isSmallSlime();
        }
        if (servant instanceof EntityRabbit) return ((EntityRabbit) servant).getRabbitType() == 99;
        return servant instanceof EntityNecromancer || servant instanceof EntityMercenary || servant instanceof EntityMob || servant instanceof EntityGhast || servant instanceof EntityShulker
                || servant instanceof EntityIronGolem || servant instanceof EntitySnowman
                || servant instanceof EntityWolf || servant instanceof EntityOcelot
                || servant instanceof EntityPolarBear || servant instanceof EntityLlama;
    }

    static void order(EntityLiving servant, EntityLivingBase target) {
        // The vanilla zombie kill hook turns villagers into new, unbound zombies.
        if (!ServantAi.isAttackable(target) || servant instanceof EntityZombie && target instanceof EntityVillager) return;
        servant.getEntityData().setInteger(ORDER_TARGET, target.getEntityId());
        if (servant.getAttackTarget() != target) {
            servant.getNavigator().clearPath();
            servant.setAttackTarget(target);
        }
    }

    static void tick(EntityLiving servant, @Nullable EntityPlayer owner) {
        EntityLivingBase target = servant.getAttackTarget();
        if (target == null || owner == null || !isOrderedTarget(servant, target)) {
            servant.getEntityData().removeTag(ORDER_TARGET);
            if (target != null) {
                servant.setAttackTarget(null);
                servant.getNavigator().clearPath();
            }
        }
        if (servant instanceof EntitySquid) {
            EntitySquid squid = (EntitySquid) servant;
            if (!squid.isInWater()) squid.setAir(300);
            if (owner == null || squid.getDistanceSq(owner) <= 9 || squid.getLeashed()
                    || squid.isRiding() || squid.isBeingRidden() || !squid.isInWater()) {
                squid.setMovementVector(0, 0, 0);
            }
        } else if (servant instanceof EntitySlime) {
            EntitySlime slime = (EntitySlime) servant;
            Path path = slime.getNavigator().getPath();
            if (path != null && !path.isFinished()) {
                PathPoint next = path.getPathPointFromIndex(path.getCurrentPathIndex());
                double offset = (int) (slime.width + 1) * 0.5;
                faceSlime(slime, next.x + offset - slime.posX, next.z + offset - slime.posZ,
                        isOrderedTarget(slime, slime.getAttackTarget()));
            }
        }
    }

    static void follow(EntityLiving servant, EntityPlayer owner, double speed) {
        if (servant instanceof EntitySquid) {
            swimToward((EntitySquid) servant, owner);
        } else if (servant instanceof EntityBat) {
            steerBat((EntityBat) servant, owner);
        } else if (servant instanceof EntityGhast || servant instanceof EntityVex) {
            flyToward(servant, owner, speed);
        } else if (servant instanceof EntityShulker) {
            relocateShulker((EntityShulker) servant, owner);
        } else if (servant instanceof EntityGuardian && !servant.isInWater()) {
            // The swimmer navigator cannot find a land path. Aim the guardian's natural flops.
            double dx = owner.posX - servant.posX;
            double dz = owner.posZ - servant.posZ;
            double scale = 0.22 / Math.max(1, Math.sqrt(dx * dx + dz * dz));
            servant.motionX = dx * scale;
            servant.motionZ = dz * scale;
        } else {
            servant.getNavigator().tryMoveToEntityLiving(owner, speed);
        }
    }

    static boolean canLand(EntityLiving servant, WorldServer world, BlockPos landing, AxisAlignedBB bounds) {
        if (servant instanceof EntitySquid) {
            return Servants.hasRoom(servant, world, bounds, true) && inWater(world, bounds);
        }
        if (servant instanceof EntityGuardian && inWater(world, bounds)) {
            return Servants.hasRoom(servant, world, bounds, true);
        }
        if (servant instanceof EntityShulker) return canAttach((EntityShulker) servant, world, landing);
        if (servant instanceof EntityBat || servant instanceof EntityGhast || servant instanceof EntityVex) {
            return safeAir(world, landing) && Servants.hasRoom(servant, world, bounds) && !world.isFlammableWithin(bounds);
        }
        return ServantAi.safeGround(world, landing) && Servants.hasRoom(servant, world, bounds);
    }

    private static boolean canAttach(EntityShulker shulker, WorldServer world, BlockPos landing) {
        EnumFacing face = shulker.getAttachmentFacing();
        BlockPos support = landing.offset(face);
        if (!world.isBlockLoaded(support, false) || !world.isSideSolid(support, face.getOpposite(), false)) {
            if (!ServantAi.safeGround(world, landing)) return false;
            face = EnumFacing.DOWN;
        }
        // The vanilla box expands opposite the attachment when the lid opens.
        AxisAlignedBB open = new AxisAlignedBB(landing).expand(
                -face.getFrontOffsetX(), -face.getFrontOffsetY(), -face.getFrontOffsetZ());
        return safeAir(world, landing) && Servants.hasRoom(shulker, world, open) && !world.isFlammableWithin(open);
    }

    private static boolean safeAir(WorldServer world, BlockPos pos) {
        return world.isBlockLoaded(pos, false) && world.isAirBlock(pos);
    }

    private static boolean inWater(WorldServer world, AxisAlignedBB bounds) {
        int minX = MathHelper.floor(bounds.minX), maxX = MathHelper.ceil(bounds.maxX);
        int minY = MathHelper.floor(bounds.minY), maxY = MathHelper.ceil(bounds.maxY);
        int minZ = MathHelper.floor(bounds.minZ), maxZ = MathHelper.ceil(bounds.maxZ);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    pos.setPos(x, y, z);
                    if (!world.isBlockLoaded(pos, false) || world.getBlockState(pos).getMaterial() != Material.WATER) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static void swimToward(EntitySquid squid, EntityPlayer owner) {
        double dx = owner.posX - squid.posX;
        double dy = owner.posY + owner.height * 0.4 - squid.posY;
        double dz = owner.posZ - squid.posZ;
        WorldServer world = (WorldServer) squid.world;
        AxisAlignedBB bounds = squid.getEntityBoundingBox();
        if (squid.isInWater() && (setSwimVector(squid, world, bounds, dx, dy, dz)
                || setSwimVector(squid, world, bounds, dx, 0, dz)
                || setSwimVector(squid, world, bounds, dx, 0, 0)
                || setSwimVector(squid, world, bounds, 0, 0, dz)
                || setSwimVector(squid, world, bounds, 0, dy, 0))) return;
        squid.setMovementVector(0, 0, 0);
    }

    private static boolean setSwimVector(EntitySquid squid, WorldServer world, AxisAlignedBB bounds,
                                         double dx, double dy, double dz) {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 0.25 || !inWater(world, bounds.expand(dx * 1.4 / length, dy * 1.4 / length, dz * 1.4 / length))) {
            return false;
        }
        float scale = (float) (0.14 / length);
        squid.setMovementVector((float) dx * scale, (float) dy * scale, (float) dz * scale);
        return true;
    }

    private static void steerBat(EntityBat bat, EntityPlayer owner) {
        WorldServer world = (WorldServer) bat.world;
        BlockPos destination = new BlockPos(owner.posX, owner.posY + 1, owner.posZ);
        if (!safeAir(world, destination)) destination = destination.down();
        if (!safeAir(world, destination)) return;
        bat.setIsBatHanging(false);
        try {
            NativeFields.BAT_DESTINATION.set(bat, destination);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot steer a servant bat", e);
        }
    }

    private static void flyToward(EntityLiving flyer, Entity target, double speed) {
        double height = flyer instanceof EntityGhast ? 2.5 : 1;
        if (!(flyer instanceof EntityGhast)) {
            flyer.getMoveHelper().setMoveTo(target.posX, target.posY + height, target.posZ, speed);
            return;
        }
        // The vanilla ghast move helper relies on its removed wander goal to stop at destinations.
        double dx = target.posX - flyer.posX;
        double dy = target.posY + height - flyer.posY;
        double dz = target.posZ - flyer.posZ;
        double scale = 0.4 / Math.max(1, Math.sqrt(dx * dx + dy * dy + dz * dz));
        flyer.motionX = dx * scale;
        flyer.motionY = dy * scale;
        flyer.motionZ = dz * scale;
        faceGhast(flyer, target);
    }

    private static void faceGhast(EntityLiving ghast, Entity target) {
        float yaw = (float) (-MathHelper.atan2(target.posX - ghast.posX, target.posZ - ghast.posZ) * 180 / Math.PI);
        ghast.rotationYaw = yaw;
        ghast.renderYawOffset = yaw;
    }

    private static void relocateShulker(EntityShulker servant, EntityPlayer owner) {
        WorldServer world = (WorldServer) servant.world;
        BlockPos center = new BlockPos(owner);
        for (int dy = 1; dy >= -1; dy--) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    int distanceSq = dx * dx + dz * dz;
                    if (distanceSq < 9 || distanceSq > 16) continue;
                    BlockPos landing = center.add(dx, dy, dz);
                    double x = landing.getX() + 0.5, z = landing.getZ() + 0.5;
                    if (owner.getDistanceSq(x, landing.getY(), z) + 1 < servant.getDistanceSq(owner)
                            && canAttach(servant, world, landing)) {
                        servant.updateArmorModifier(0);
                        servant.setPositionAndUpdate(x, landing.getY(), z);
                        servant.setAttachmentPos(landing);
                        return;
                    }
                }
            }
        }
    }

    private static void faceSlime(EntitySlime slime, double dx, double dz, boolean aggressive) {
        if (slimeSteeringBroken || dx * dx + dz * dz < 0.0001) return;
        EntityMoveHelper move = slime.getMoveHelper();
        try {
            if (slimeDirection == null) {
                slimeDirection = MethodHandles.lookup().unreflect(ObfuscationReflectionHelper.findMethod(
                        move.getClass(), "func_179920_a", void.class, float.class, boolean.class))
                        .asType(MethodType.methodType(void.class, EntityMoveHelper.class, float.class, boolean.class));
            }
            float yaw = (float) (MathHelper.atan2(dz, dx) * 180 / Math.PI) - 90;
            slimeDirection.invokeExact(move, yaw, aggressive);
        } catch (Throwable e) {
            // Without the move-helper hook a slime simply keeps its vanilla steering.
            slimeSteeringBroken = true;
            org.apache.logging.log4j.LogManager.getLogger("NecroCraft").error("Cannot steer a servant slime", e);
        }
    }

    private static boolean isOrderedTarget(EntityLiving servant, @Nullable EntityLivingBase target) {
        return target != null && target.world == servant.world && ServantAi.isAttackable(target)
                && servant.getEntityData().hasKey(ORDER_TARGET)
                && servant.getEntityData().getInteger(ORDER_TARGET) == target.getEntityId();
    }

    @SubscribeEvent
    public static void rejectCollisionTarget(LivingSetAttackTargetEvent event) {
        // Iron golems can set a new target directly when colliding, bypassing the target task list.
        if (!(event.getEntityLiving() instanceof EntityIronGolem) || event.getEntityLiving().world.isRemote
                || event.getTarget() == null || Servants.ownerOf(event.getEntityLiving()) == null) return;
        EntityIronGolem golem = (EntityIronGolem) event.getEntityLiving();
        if (isOrderedTarget(golem, event.getTarget())) return;
        Entity ordered = golem.getEntityData().hasKey(ORDER_TARGET)
                ? golem.world.getEntityByID(golem.getEntityData().getInteger(ORDER_TARGET)) : null;
        golem.setAttackTarget(ordered instanceof EntityLivingBase && isOrderedTarget(golem, (EntityLivingBase) ordered)
                ? (EntityLivingBase) ordered : null);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void denyGriefing(EntityMobGriefingEvent event) {
        Entity source = event.getEntity();
        if (!source.world.isRemote && (source instanceof EntitySnowman || source instanceof EntityBlaze)
                && Servants.ownerOf(source) != null) event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void denyReinforcements(ZombieEvent.SummonAidEvent event) {
        Entity source = event.getEntity();
        if ((source instanceof EntityHusk || source instanceof EntityZombieVillager || source instanceof EntityPigZombie)
                && Servants.ownerOf(source) != null) event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public static void denyCuring(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof EntityZombieVillager && event.getItemStack().getItem() == Items.GOLDEN_APPLE
                && event.getItemStack().getMetadata() == 0 && Servants.ownerOf(event.getTarget()) != null
                && ((EntityZombieVillager) event.getTarget()).isPotionActive(MobEffects.WEAKNESS)) {
            event.setCancellationResult(EnumActionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void bindProjectileLifetime(EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote) return;
        Entity projectile = event.getEntity();
        // Some vanilla projectiles lose their shooter after a reload, bypassing true-source protection.
        if (projectile.getEntityData().getBoolean(SERVANT_PROJECTILE)) {
            event.setCanceled(true);
            return;
        }
        Entity source = null;
        if (projectile instanceof EntityArrow) {
            Entity shooter = ((EntityArrow) projectile).shootingEntity;
            if (shooter instanceof EntityStray || shooter instanceof EntityIllusionIllager) source = shooter;
        } else if (projectile instanceof EntityLlamaSpit) {
            source = ((EntityLlamaSpit) projectile).owner;
        } else if (projectile instanceof EntitySnowball) {
            Entity shooter = ((EntitySnowball) projectile).getThrower();
            if (shooter instanceof EntitySnowman) source = shooter;
        } else if (projectile instanceof EntitySmallFireball) {
            Entity shooter = ((EntitySmallFireball) projectile).shootingEntity;
            if (shooter instanceof EntityBlaze || shooter instanceof EntityGhast) source = shooter;
        } else if (projectile instanceof EntityPotion) {
            Entity shooter = ((EntityPotion) projectile).getThrower();
            if (shooter instanceof EntityWitch) source = shooter;
        } else if (projectile instanceof EntityEvokerFangs) {
            source = ((EntityEvokerFangs) projectile).getCaster();
        }
        if (source != null && Servants.ownerOf(source) != null) {
            projectile.getEntityData().setBoolean(SERVANT_PROJECTILE, true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void limitProjectileImpact(ProjectileImpactEvent event) {
        Entity projectile = event.getEntity();
        if (projectile.world.isRemote || !projectile.getEntityData().getBoolean(SERVANT_PROJECTILE)) return;
        if (projectile instanceof EntityPotion) {
            EntityPotion potion = (EntityPotion) projectile;
            EntityLivingBase shooter = potion.getThrower();
            Entity hit = event.getRayTraceResult().entityHit;
            if (shooter instanceof EntityWitch && shooter.isEntityAlive() && hit instanceof EntityLivingBase
                    && isOrderedTarget((EntityWitch) shooter, (EntityLivingBase) hit)) {
                EntityLivingBase victim = (EntityLivingBase) hit;
                victim.attackEntityFrom(DamageSource.causeIndirectMagicDamage(potion, shooter),
                        victim.isEntityUndead() ? 4 : 6);
            }
            potion.world.playEvent(2007, new BlockPos(potion), PotionUtils.getColor(potion.getPotion()));
            event.setCanceled(true);
            potion.setDead();
        } else if (projectile instanceof EntitySmallFireball
                && event.getRayTraceResult().typeOfHit == RayTraceResult.Type.BLOCK) {
            event.setCanceled(true);
            projectile.setDead();
        }
    }

    private static final class NativeFields {
        private static final Field BAT_DESTINATION = ObfuscationReflectionHelper.findField(EntityBat.class, "field_82237_a");
        private static final DataParameter<Integer> GUARDIAN_BEAM = ObfuscationReflectionHelper.getPrivateValue(
                EntityGuardian.class, null, "field_184723_b");
    }

    private static final class BearAttack extends EntityAIAttackMelee {
        private final EntityPolarBear bear;

        BearAttack(EntityPolarBear bear) {
            super(bear, 1.25, true);
            this.bear = bear;
        }

        @Override
        protected void checkAndPerformAttack(EntityLivingBase target, double distanceSq) {
            double reach = getAttackReachSqr(target);
            if (distanceSq <= reach && attackTick <= 0) {
                attackTick = 20;
                bear.attackEntityAsMob(target);
                bear.setStanding(false);
            } else if (distanceSq <= reach * 2) {
                if (attackTick <= 0) attackTick = 20;
                bear.setStanding(attackTick <= 10);
            } else {
                attackTick = 20;
                bear.setStanding(false);
            }
        }

        @Override
        public void resetTask() {
            super.resetTask();
            bear.setStanding(false);
        }
    }

    private static final class ContactAttack extends EntityAIBase {
        private final EntityLiving servant;
        private int repath;
        private int cooldown;

        ContactAttack(EntityLiving servant) {
            this.servant = servant;
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            return isOrderedTarget(servant, servant.getAttackTarget());
        }

        @Override
        public void updateTask() {
            EntityLivingBase target = servant.getAttackTarget();
            if (!isOrderedTarget(servant, target)) return;
            if (cooldown > 0) cooldown--;
            servant.getLookHelper().setLookPositionWithEntity(target, 30, 30);
            if (servant instanceof EntityVex) {
                EntityVex vex = (EntityVex) servant;
                vex.setCharging(true);
                vex.getMoveHelper().setMoveTo(target.posX, target.posY + target.height * 0.4, target.posZ, 1);
                if (cooldown == 0 && vex.getEntityBoundingBox().grow(0.1).intersects(target.getEntityBoundingBox())
                        && vex.canEntityBeSeen(target)) {
                    cooldown = 20;
                    vex.attackEntityAsMob(target);
                    vex.setCharging(false);
                }
            } else {
                EntitySlime slime = (EntitySlime) servant;
                double reach = Math.max(0.6 * slime.getSlimeSize(), (slime.width + target.width) * 0.5);
                if (slime.getDistanceSq(target) <= reach * reach && slime.canEntityBeSeen(target)) {
                    slime.getNavigator().clearPath();
                    if (cooldown == 0) {
                        cooldown = 20;
                        int damage = slime.getSlimeSize() + (slime instanceof EntityMagmaCube ? 2 : 0);
                        if (target.attackEntityFrom(DamageSource.causeMobDamage(slime), damage)) {
                            slime.playSound(SoundEvents.ENTITY_SLIME_ATTACK, 1, 1);
                        }
                    }
                } else if (--repath <= 0) {
                    repath = 10;
                    slime.getNavigator().tryMoveToEntityLiving(target, COMBAT_SPEED);
                }
            }
        }

        @Override
        public void resetTask() {
            if (servant instanceof EntityVex) ((EntityVex) servant).setCharging(false);
            servant.getNavigator().clearPath();
            repath = 0;
        }
    }

    private enum Shot {
        GUARDIAN(15, 10, 20), SHULKER(16, 15, 35), BLAZE(18, 15, 25), GHAST(24, 20, 30),
        WITCH(10, 10, 35), EVOKER(12, 20, 50);

        final double rangeSq;
        final int windup;
        final int cooldown;

        Shot(int range, int windup, int cooldown) {
            this.rangeSq = range * range;
            this.windup = windup;
            this.cooldown = cooldown;
        }

        @Nullable
        static Shot of(EntityLiving servant) {
            if (servant instanceof EntityGuardian) return GUARDIAN;
            if (servant instanceof EntityShulker) return SHULKER;
            if (servant instanceof EntityBlaze) return BLAZE;
            if (servant instanceof EntityGhast) return GHAST;
            if (servant instanceof EntityWitch) return WITCH;
            if (servant instanceof EntityEvoker) return EVOKER;
            return null;
        }
    }

    private static final class RangedAttack extends EntityAIBase {
        private final EntityLiving servant;
        private final Shot shot;
        private EntityLivingBase target;
        private int charge;
        private int cooldown;
        private int repath;

        RangedAttack(EntityLiving servant, Shot shot) {
            this.servant = servant;
            this.shot = shot;
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            return isOrderedTarget(servant, servant.getAttackTarget());
        }

        @Override
        public void startExecuting() {
            target = servant.getAttackTarget();
        }

        @Override
        public boolean shouldContinueExecuting() {
            return target == servant.getAttackTarget() && isOrderedTarget(servant, target);
        }

        @Override
        public void updateTask() {
            if (target != servant.getAttackTarget() || !isOrderedTarget(servant, target)) return;
            servant.getLookHelper().setLookPositionWithEntity(target, 90, 90);
            if (shot == Shot.GHAST) faceGhast(servant, target);
            if (cooldown > 0) cooldown--;
            if (servant.getDistanceSq(target) > shot.rangeSq || !servant.getEntitySenses().canSee(target)) {
                cancelCharge();
                if (--repath <= 0) {
                    repath = 10;
                    if (shot == Shot.GHAST) flyToward(servant, target, 1);
                    else if (shot != Shot.SHULKER) servant.getNavigator().tryMoveToEntityLiving(target, COMBAT_SPEED);
                }
                return;
            }
            servant.getNavigator().clearPath();
            if (cooldown > 0) return;
            if (++charge == 1) setCharging(true);
            int windup = shot.windup + (shot == Shot.GUARDIAN ? ((EntityGuardian) servant).getAttackDuration() : 0);
            if (charge >= windup) {
                fire();
                cancelCharge();
                cooldown = shot.cooldown;
            }
        }

        @Override
        public void resetTask() {
            cancelCharge();
            servant.getNavigator().clearPath();
            target = null;
            repath = 0;
        }

        private void cancelCharge() {
            if (charge != 0) setCharging(false);
            charge = 0;
        }

        private void setCharging(boolean charging) {
            switch (shot) {
                case GUARDIAN:
                    servant.getDataManager().set(NativeFields.GUARDIAN_BEAM, charging ? target.getEntityId() : 0);
                    if (charging) servant.world.setEntityState(servant, (byte) 21);
                    break;
                case SHULKER: ((EntityShulker) servant).updateArmorModifier(charging ? 100 : 0); break;
                case BLAZE: ((EntityBlaze) servant).setOnFire(charging); break;
                case GHAST:
                    ((EntityGhast) servant).setAttacking(charging);
                    if (charging) servant.playSound(SoundEvents.ENTITY_GHAST_WARN, 1, 1);
                    break;
                case EVOKER:
                    ((EntityEvoker) servant).setSpellType(charging ? EntitySpellcasterIllager.SpellType.FANGS
                            : EntitySpellcasterIllager.SpellType.NONE);
                    break;
                default: break;
            }
        }

        private void fire() {
            switch (shot) {
                case GUARDIAN:
                    target.attackEntityFrom(DamageSource.causeIndirectMagicDamage(servant, servant), 6);
                    break;
                case SHULKER:
                    EntityShulker shulker = (EntityShulker) servant;
                    EntityShulkerBullet bullet = new EntityShulkerBullet(servant.world, servant, target,
                            shulker.getAttachmentFacing().getAxis());
                    if (servant.world.spawnEntity(bullet)) bullet.getEntityData().setBoolean(SERVANT_PROJECTILE, true);
                    servant.playSound(SoundEvents.ENTITY_SHULKER_SHOOT, 1, 1);
                    break;
                case BLAZE:
                case GHAST:
                    // Neither servant launches a large fireball: it could explode or be redirected by a player.
                    double y = servant.posY + servant.height * 0.5;
                    EntitySmallFireball fireball = new EntitySmallFireball(servant.world, servant, target.posX - servant.posX,
                            target.posY + target.height * 0.5 - y, target.posZ - servant.posZ);
                    fireball.setPosition(servant.posX, y, servant.posZ);
                    servant.world.spawnEntity(fireball);
                    servant.playSound(shot == Shot.BLAZE ? SoundEvents.ENTITY_BLAZE_SHOOT : SoundEvents.ENTITY_GHAST_SHOOT, 1, 1);
                    break;
                case WITCH:
                    ItemStack stack = PotionUtils.addPotionToItemStack(new ItemStack(Items.SPLASH_POTION),
                            target.isEntityUndead() ? PotionTypes.HEALING : PotionTypes.HARMING);
                    EntityPotion potion = new EntityPotion(servant.world, servant, stack);
                    double dx = target.posX - potion.posX, dz = target.posZ - potion.posZ;
                    potion.shoot(dx, target.posY + target.height * 0.5 - potion.posY + Math.sqrt(dx * dx + dz * dz) * 0.2,
                            dz, 0.75F, 4);
                    servant.world.spawnEntity(potion);
                    servant.playSound(SoundEvents.ENTITY_WITCH_THROW, 1, 1);
                    break;
                case EVOKER:
                    spawnFang();
                    break;
            }
        }

        private void spawnFang() {
            BlockPos base = new BlockPos(target.posX, target.posY, target.posZ);
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos pos = base.up(dy);
                if (!servant.world.isBlockLoaded(pos.down(), false)
                        || !servant.world.isSideSolid(pos.down(), EnumFacing.UP, false)) continue;
                AxisAlignedBB surface = servant.world.getBlockState(pos).getCollisionBoundingBox(servant.world, pos);
                double y = pos.getY() + (surface == null ? 0 : surface.maxY);
                float yaw = (float) MathHelper.atan2(target.posZ - servant.posZ, target.posX - servant.posX);
                servant.world.spawnEntity(new EntityEvokerFangs(servant.world, target.posX, y, target.posZ, yaw, 0, servant));
                return;
            }
        }
    }
}
