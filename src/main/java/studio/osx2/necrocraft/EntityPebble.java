package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/** The stone the vagrant throws instead of fighting with a blade. */
public final class EntityPebble extends EntityThrowable {
    public EntityPebble(World world) { super(world); }

    public EntityPebble(World world, EntityLivingBase thrower) { super(world, thrower); }

    @Override protected void onImpact(RayTraceResult hit) {
        if (world.isRemote) return;
        EntityLivingBase thrower = getThrower();
        if (hit.entityHit != null) {
            if (hit.entityHit == thrower) return;
            // No friendly fire between a servant, its owner and the owner's other servants.
            java.util.UUID owner = thrower == null ? null : Servants.ownerOf(thrower);
            boolean friend = owner != null && (owner.equals(hit.entityHit.getUniqueID()) || owner.equals(Servants.ownerOf(hit.entityHit)));
            if (!friend) hit.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(this, thrower), 3F);
        }
        playSound(SoundEvents.BLOCK_STONE_HIT, .8F, 1.4F);
        ((WorldServer) world).spawnParticle(EnumParticleTypes.CRIT, posX, posY, posZ, 6, .1, .1, .1, .05);
        setDead();
    }
}
