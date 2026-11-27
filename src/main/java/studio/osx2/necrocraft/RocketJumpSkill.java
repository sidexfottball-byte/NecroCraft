package studio.osx2.necrocraft;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.WeakHashMap;

final class RocketJumpSkill implements CreeperSkill {
    private static final Map<EntityCreature, Long> JUMPING = new WeakHashMap<>();

    @Override
    public int slot() { return 2; }

    @Override
    public int cooldownSeconds() { return CreeperSkills.CONFIG.jumpCooldown; }

    @Override
    public boolean activate(EntityPlayerMP owner, EntityCreeper creeper, int rank, boolean alternate) {
        EntityLivingBase target = alternate ? owner : creeper;
        if (!target.onGround || target.isInWater() || target.isInLava() || target.isRiding() || target.isBeingRidden()
                || (alternate && owner.capabilities.isFlying)) {
            CreeperSkills.status(owner, "jump_ground");
            return false;
        }
        NecroCraftConfig.CreeperSkills config = CreeperSkills.CONFIG;
        double range = atRank(config.jumpFirstRange, config.jumpLastRange, rank);
        double factor = 1;
        double travel = 0;
        double height = 0;
        double lift = ParrotSkills.scale(config.jumpLift);
        int ticks = 0;
        do {
            travel += factor;
            height += lift;
            lift = (lift - .08) * .98;
            factor *= .91;
            ticks++;
        } while (height > 0);

        Vec3d push = Vec3d.fromPitchYaw(0, owner.rotationYaw).scale(range / travel);
        target.motionX = push.x;
        target.motionY = lift;
        target.motionZ = push.z;
        target.onGround = false;
        target.fallDistance = 0;
        target.velocityChanged = true;
        if (!alternate) {
            creeper.getNavigator().clearPath();
            JUMPING.put(creeper, creeper.world.getTotalWorldTime() + ticks + 4);
        }
        owner.getServerWorld().spawnParticle(EnumParticleTypes.CLOUD,
                target.posX, target.posY + .16, target.posZ, 24, .42, .12, .42, .1);
        target.playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, .85F, 1.25F);
        return true;
    }

    static boolean jumping(EntityCreature creeper) {
        Long until = JUMPING.get(creeper);
        if (until == null) return false;
        if (creeper.onGround || creeper.world.getTotalWorldTime() >= until) {
            JUMPING.remove(creeper);
            return false;
        }
        return true;
    }

    static void clearSession() { JUMPING.clear(); }
}
