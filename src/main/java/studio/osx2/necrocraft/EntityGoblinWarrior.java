package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * The spear of the tribe: thrusts from further than a sword reaches, sweeps, parries from the front and rallies. At a
 * distance it throws the spear and then has to go and fetch it.
 */
public final class EntityGoblinWarrior extends EntityGoblin {
    private static final DataParameter<Boolean> ARMED = EntityDataManager.createKey(EntityGoblinWarrior.class, DataSerializers.BOOLEAN);
    private boolean cried;
    private int blows, nextThrow;
    private EntityGoblinSpear spear;

    public EntityGoblinWarrior(World world) { super(world); }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(28);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.26);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(4);
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(ARMED, true);
    }

    /** Whether the spear is in the hand. */
    public boolean armed() { return dataManager.get(ARMED); }

    @Override void habits() {
        tasks.addTask(2, new Fetch());
        tasks.addTask(3, new Rally());
        tasks.addTask(4, new Throw());
    }

    @Override double reach() { return 3; }

    /** Let fly now, whatever the pause between throws: the enemy is held fast. */
    void throwAt(EntityLivingBase target) {
        if (!armed()) return;
        setAttackTarget(target);
        getNavigator().clearPath();
        faceEntity(target, 180, 40);
        perform(THROW);
    }

    @Override void attack() {
        if (++blows % 3 == 0) {
            perform(ATTACK2);
            rest(34);
        } else {
            perform(ATTACK);
            rest(24);
        }
    }

    @Override void during(int move, int tick) {
        if (move == THROW) {
            EntityLivingBase target = getAttackTarget();
            if (target != null && tick < 10) faceEntity(target, 40, 40);
            if (tick == 10 && target != null && armed()) {
                spear = new EntityGoblinSpear(this, target);
                world.spawnEntity(spear);
                dataManager.set(ARMED, false);
                playSound(SoundEvents.ENTITY_ARROW_SHOOT, 1F, .6F);
            }
        } else if (move == PICKUP && tick == 8) {
            if (spear != null) spear.setDead();
            spear = null;
            dataManager.set(ARMED, true);
            nextThrow = ticksExisted + 160;
            playSound(SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1F, 1.3F);
        } else if (move == ATTACK) {
            if (tick == 4) {
                // The lunge carries the whole goblin forward.
                double yaw = Math.toRadians(renderYawOffset);
                motionX -= Math.sin(yaw) * .32;
                motionZ += Math.cos(yaw) * .32;
                velocityChanged = true;
            }
            if (tick == 7) strike(getAttackTarget(), 3, 1F);
        } else if (move == ATTACK2 && tick == 10) {
            // Everybody in front.
            Vec3d ahead = Vec3d.fromPitchYaw(0, renderYawOffset);
            playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1F, .8F);
            for (EntityLivingBase near : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(2.8, .5, 2.8))) {
                if (near == this || near instanceof EntityGoblin && sameSide((EntityGoblin) near)) continue;
                Vec3d to = new Vec3d(near.posX - posX, 0, near.posZ - posZ).normalize();
                if (ahead.dotProduct(to) > .1) strike(near, 2.8, .8F);
            }
        } else if (move == WARCRY && tick == 10) {
            playSound(SoundEvents.ENTITY_WOLF_GROWL, 1.6F, 1.4F);
            playSound(NecroSounds.GOBLIN_CRY, 1.6F, 1F);
            for (EntityGoblin kin : world.getEntitiesWithinAABB(EntityGoblin.class, getEntityBoundingBox().grow(12, 5, 12), g -> sameSide(g))) {
                kin.addPotionEffect(new PotionEffect(MobEffects.SPEED, 120, 0));
                kin.addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 120, 0));
                if (kin.getAttackTarget() == null && Servants.ownerOf(this) == null) kin.setAttackTarget(getAttackTarget());
                if (world instanceof WorldServer)
                    ((WorldServer) world).spawnParticle(EnumParticleTypes.VILLAGER_ANGRY, kin.posX, kin.posY + 1.6, kin.posZ, 3, .2, .1, .2, 0D);
            }
        }
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        Entity from = source.getImmediateSource();
        if (!world.isRemote && from != null && !(from instanceof EntityGoblin) && !source.isUnblockable() && !source.isExplosion()
                && armed() && (move() == NONE || move() == BLOCK) && hurtResistantTime <= maxHurtResistantTime / 2 && rand.nextInt(5) < 2) {
            Vec3d ahead = Vec3d.fromPitchYaw(0, renderYawOffset);
            if (ahead.dotProduct(new Vec3d(from.posX - posX, 0, from.posZ - posZ).normalize()) > .3) {
                perform(BLOCK);
                playSound(SoundEvents.ITEM_SHIELD_BLOCK, 1F, 1.2F);
                return super.attackEntityFrom(source, amount * .25F);
            }
        }
        return super.attackEntityFrom(source, amount);
    }

    /** An enemy out of reach but in sight: let fly. */
    private class Throw extends EntityAIBase {
        Throw() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            if (move() == THROW) return true;
            EntityLivingBase target = getAttackTarget();
            if (!armed() || busy() || !onGround || target == null || ticksExisted < nextThrow) return false;
            double distance = getDistance(target);
            return distance > 5 && distance < 15 && getEntitySenses().canSee(target);
        }

        @Override public void startExecuting() {
            getNavigator().clearPath();
            if (getAttackTarget() != null) faceEntity(getAttackTarget(), 180, 40);
            if (!busy()) perform(THROW);
        }
    }

    /** Without the spear there is nothing to do but go and get it. */
    private class Fetch extends EntityAIBase {
        private int tried;

        Fetch() { setMutexBits(3); }

        @Override public boolean shouldExecute() { return !armed() && move() != THROW; }

        @Override public void startExecuting() { tried = 0; }

        @Override public void updateTask() {
            if (move() == PICKUP) return;
            // Gone, or somewhere it cannot get to: a spare comes off its back.
            if (spear == null || spear.isDead || ++tried > 200) {
                if (spear != null) spear.setDead();
                spear = null;
                dataManager.set(ARMED, true);
                return;
            }
            if (!spear.stuck()) return;
            getLookHelper().setLookPositionWithEntity(spear, 40, 40);
            double dx = spear.posX - posX, dz = spear.posZ - posZ;
            if (dx * dx + dz * dz < 2.2 && Math.abs(spear.posY - posY) < 2) {
                getNavigator().clearPath();
                perform(PICKUP);
            } else if (getNavigator().noPath() || tried % 10 == 0) {
                getNavigator().tryMoveToXYZ(spear.posX, spear.posY, spear.posZ, 1.25);
            }
        }
    }

    /** Once, on first seeing an enemy: a war cry that wakes and quickens the others. */
    private class Rally extends EntityAIBase {
        Rally() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            return move() == WARCRY || !cried && getAttackTarget() != null && onGround && !busy();
        }

        @Override public void startExecuting() {
            cried = true;
            if (getAttackTarget() != null) faceEntity(getAttackTarget(), 180, 40);
            if (!busy()) perform(WARCRY);
        }
    }
}
