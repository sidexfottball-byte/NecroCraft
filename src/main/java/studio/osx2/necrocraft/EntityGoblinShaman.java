package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/** Heals the wounded, beats the drum so that all run faster, and keeps well back from the enemy. */
public final class EntityGoblinShaman extends EntityGoblin {
    private int nextHeal = 40, nextDrum = 20;
    private net.minecraft.entity.EntityLivingBase patient;

    public EntityGoblinShaman(World world) { super(world); }

    @Override protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(22);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.28);
    }

    @Override void habits() {
        tasks.addTask(2, new Heal());
        tasks.addTask(3, new Drum());
        tasks.addTask(4, new Back());
    }

    @Override int hitTick() { return 7; }

    private WorldServer server() { return (WorldServer) world; }

    @Override void during(int move, int tick) {
        super.during(move, tick);
        if (move == HEAL && patient != null && patient.isEntityAlive()) {
            if (tick < 20) faceEntity(patient, 30, 30);
            if (tick % 4 == 0) {
                // A string of sparks from the staff to the wound.
                for (int i = 1; i < 10; i++)
                    server().spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, posX + (patient.posX - posX) * i / 10,
                            posY + 1.6 + (patient.posY + 1 - posY - 1.6) * i / 10, posZ + (patient.posZ - posZ) * i / 10, 1, .05, .05, .05, 0D);
            }
            if (tick == 20) {
                patient.heal(Servants.ownerOf(this) == null ? 10 : 6);
                playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1F, 1.4F);
                server().spawnParticle(EnumParticleTypes.HEART, patient.posX, patient.posY + patient.height + .3, patient.posZ, 5, .3, .2, .3, 0D);
            }
        } else if (move == DRUM) {
            if (tick >= 4 && tick <= 28 && tick % 3 == 1) {
                playSound(SoundEvents.BLOCK_NOTE_BASEDRUM, 3F, .6F);
                server().spawnParticle(EnumParticleTypes.NOTE, posX, posY + 1.8, posZ, 1, .4, .2, .4, 1D);
            }
            if (tick != 28) return;
            for (EntityLivingBase kin : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(20, 6, 20),
                    g -> g.isEntityAlive() && friend(g))) {
                kin.addPotionEffect(new PotionEffect(MobEffects.SPEED, 160, 1));
                server().spawnParticle(EnumParticleTypes.NOTE, kin.posX, kin.posY + kin.height + .3, kin.posZ, 2, .2, .1, .2, 1D);
            }
        }
    }

    private class Heal extends EntityAIBase {
        Heal() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            if (move() == HEAL) return true;
            if (ticksExisted < nextHeal || busy() || held() || !onGround) return false;
            patient = null;
            for (EntityLivingBase kin : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(12, 4, 12),
                    g -> g.isEntityAlive() && friend(g) && g.getHealth() < g.getMaxHealth() * .7F))
                if (getEntitySenses().canSee(kin) && (patient == null || kin.getHealth() / kin.getMaxHealth() < patient.getHealth() / patient.getMaxHealth()))
                    patient = kin;
            return patient != null;
        }

        @Override public void startExecuting() {
            if (busy()) return;
            nextHeal = ticksExisted + (Servants.ownerOf(EntityGoblinShaman.this) == null ? 120 : 200);
            getNavigator().clearPath();
            perform(HEAL);
        }
    }

    private class Drum extends EntityAIBase {
        Drum() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            return move() == DRUM || getAttackTarget() != null && ticksExisted >= nextDrum && !busy() && !held() && onGround;
        }

        @Override public void startExecuting() {
            if (busy()) return;
            nextDrum = ticksExisted + 320;
            getNavigator().clearPath();
            perform(DRUM);
        }
    }

    /** Steps away from an enemy who comes close; fights only when there is nowhere to go. */
    private class Back extends EntityAIBase {
        private Vec3d spot;

        Back() { setMutexBits(3); }

        @Override public boolean shouldExecute() {
            EntityLivingBase target = getAttackTarget();
            if (target == null || busy() || held() || getDistance(target) > 7) return false;
            spot = RandomPositionGenerator.findRandomTargetBlockAwayFrom(EntityGoblinShaman.this, 8, 4, target.getPositionVector());
            return spot != null;
        }

        @Override public void startExecuting() { getNavigator().tryMoveToXYZ(spot.x, spot.y, spot.z, 1.15); }

        @Override public boolean shouldContinueExecuting() { return !getNavigator().noPath(); }
    }
}
