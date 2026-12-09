package studio.osx2.necrocraft;

import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemAxe;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The big shield of the tribe: it stops one blow from the front and then needs a few seconds before it can stop another;
 * an axe knocks it aside at once. Stands between the enemy and the king, shaman or spearmen, shoulder to shoulder with the other
 * defenders, and kneels for a comrade to spring off the shield.
 */
public final class EntityGoblinDefender extends EntityGoblin {
    private int open;

    public EntityGoblinDefender(World world) {
        super(world);
        setSize(.8F, 1.45F);
    }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(28);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.25);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(4);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.6);
    }

    @Override void habits() { tasks.addTask(4, new Wall()); }

    @Override void attack() {
        perform(ATTACK);
        rest(32);
    }

    @Override void during(int move, int tick) {
        EntityLivingBase target = getAttackTarget();
        if (move == ATTACK && tick == 6 && strike(target, 2.3, 1F)) target.knockBack(this, 1.1F, posX - target.posX, posZ - target.posZ);
    }

    @Override public void onLivingUpdate() {
        super.onLivingUpdate();
        if (!world.isRemote && open > 0) open--;
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        Entity from = source.getImmediateSource();
        if (!world.isRemote && from != null && !(from instanceof EntityGoblin) && !source.isUnblockable() && !source.isExplosion()
                && open == 0 && move() != CROUCH && hurtResistantTime <= maxHurtResistantTime / 2) {
            Vec3d ahead = Vec3d.fromPitchYaw(0, renderYawOffset);
            if (ahead.dotProduct(new Vec3d(from.posX - posX, 0, from.posZ - posZ).normalize()) > .35) {
                if (from instanceof EntityLivingBase && ((EntityLivingBase) from).getHeldItemMainhand().getItem() instanceof ItemAxe) {
                    open = 70;
                    playSound(SoundEvents.ITEM_SHIELD_BREAK, 1F, .9F);
                } else {
                    if (!busy()) perform(BLOCK);
                    playSound(SoundEvents.ITEM_SHIELD_BLOCK, 1F, .8F);
                    hurtResistantTime = maxHurtResistantTime;
                    // The shield needs a moment to come up again: the next three seconds are the attacker's.
                    open = 60;
                    return false;
                }
            }
        }
        return super.attackEntityFrom(source, amount);
    }

    /** Whom the shield is for: the king first, then the shaman, then a spearman. */
    private EntityLivingBase ward() {
        java.util.UUID master = Servants.ownerOf(this);
        if (master != null) {
            // In service the shield is for the master.
            EntityLivingBase owner = world.getPlayerEntityByUUID(master);
            return owner != null && owner.isEntityAlive() && getDistanceSq(owner) < 14 * 14 ? owner : null;
        }
        EntityGoblin best = null;
        int rank = 0;
        for (EntityGoblin kin : world.getEntitiesWithinAABB(EntityGoblin.class, getEntityBoundingBox().grow(14, 4, 14),
                g -> g != this && g.isEntityAlive() && Servants.ownerOf(g) == null)) {
            int worth = kin instanceof EntityGoblinKing ? 3 : kin instanceof EntityGoblinShaman ? 2
                    : kin instanceof EntityGoblinWarrior && ((EntityGoblinWarrior) kin).armed() ? 1 : 0;
            if (worth > rank) {
                rank = worth;
                best = kin;
            }
        }
        return best;
    }

    /** The place in the line before the ward, facing the enemy; null when there is nobody to cover. */
    private Vec3d post(EntityLivingBase target) {
        EntityLivingBase ward = ward();
        if (ward == null) return null;
        Vec3d way = new Vec3d(target.posX - ward.posX, 0, target.posZ - ward.posZ);
        if (way.lengthSquared() < 9) return null;
        way = way.normalize();
        List<EntityGoblinDefender> line = world.getEntitiesWithinAABB(EntityGoblinDefender.class, ward.getEntityBoundingBox().grow(14, 4, 14),
                g -> g.isEntityAlive() && sameSide(g));
        line.sort((a, b) -> Integer.compare(a.getEntityId(), b.getEntityId()));
        double side = (line.indexOf(this) - (line.size() - 1) / 2.0) * 1.1;
        return new Vec3d(ward.posX + way.x * 2.5 - way.z * side, ward.posY, ward.posZ + way.z * 2.5 + way.x * side);
    }

    private class Wall extends EntityAIBase {
        private Vec3d post;

        Wall() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            EntityLivingBase target = getAttackTarget();
            if (target == null || !target.isEntityAlive() || getDistance(target) < 3.5 || held() || busy()) return false;
            if (ticksExisted % 5 == 0 || post == null) post = post(target);
            return post != null;
        }

        @Override public void updateTask() {
            EntityLivingBase target = getAttackTarget();
            if (target == null || post == null) return;
            if (getDistanceSq(post.x, posY, post.z) > .6) {
                if (getNavigator().noPath() || ticksExisted % 10 == 0) getNavigator().tryMoveToXYZ(post.x, post.y, post.z, 1.1);
            } else {
                getNavigator().clearPath();
                faceEntity(target, 40, 40);
            }
            getLookHelper().setLookPositionWithEntity(target, 40, 40);
        }
    }
}
