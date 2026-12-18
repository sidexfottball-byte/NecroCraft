package studio.osx2.necrocraft;

import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * The Lanternkeeper's soul wisp: a slow homing spark that bursts on the first creature it touches (4 damage).
 * It turns gently, so a sidestep at the last moment beats it, and it does not pass through blocks. Draft numbers.
 */
public final class EntitySoulWisp extends Entity {
    static final float DAMAGE = 4;
    static final double SPEED = 0.42, TURN = 0.18;
    static final int LIFE = 80;

    private EntityCryptLanternkeeper thrower;
    private EntityLivingBase target;
    private UUID throwerId, targetId;

    public EntitySoulWisp(World world) {
        super(world);
        setSize(0.3F, 0.3F);
        noClip = true;
    }

    EntitySoulWisp(World world, EntityCryptLanternkeeper thrower, EntityLivingBase target) {
        this(world);
        this.thrower = thrower;
        this.target = target;
        float yaw = thrower.renderYawOffset * 0.017453292F;
        // from the lantern, on the right side of the body
        setPosition(thrower.posX - Math.cos(yaw) * 0.36, thrower.posY + 0.9, thrower.posZ - Math.sin(yaw) * 0.36);
        Vec3d aim = new Vec3d(target.posX - posX, target.posY + target.height * 0.5 - posY, target.posZ - posZ).normalize().scale(SPEED);
        motionX = aim.x; motionY = aim.y + 0.12; motionZ = aim.z;
    }

    @Override protected void entityInit() {}

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) {
            world.spawnParticle(EnumParticleTypes.END_ROD, posX, posY, posZ, -motionX * 0.1, -motionY * 0.1, -motionZ * 0.1);
            if (rand.nextBoolean()) world.spawnParticle(EnumParticleTypes.SPELL_INSTANT, posX, posY, posZ, 0, 0, 0);
        } else {
            if (thrower == null && throwerId != null) thrower = find(throwerId, EntityCryptLanternkeeper.class);
            if (target == null && targetId != null) target = find(targetId, EntityLivingBase.class);
            if (ticksExisted > LIFE || thrower == null || !thrower.isEntityAlive()) { burst(); return; }
            if (target != null && target.isEntityAlive() && target.world == world) {
                Vec3d want = new Vec3d(target.posX - posX, target.posY + target.height * 0.5 - posY, target.posZ - posZ).normalize().scale(SPEED);
                motionX += (want.x - motionX) * TURN;
                motionY += (want.y - motionY) * TURN;
                motionZ += (want.z - motionZ) * TURN;
            }
        }
        Vec3d from = new Vec3d(posX, posY, posZ), to = from.addVector(motionX, motionY, motionZ);
        RayTraceResult wall = world.rayTraceBlocks(from, to, false, true, false);
        if (wall != null && wall.typeOfHit == RayTraceResult.Type.BLOCK) {
            if (!world.isRemote) burst();
            return;
        }
        setPosition(to.x, to.y, to.z);
        if (world.isRemote) return;
        for (EntityLivingBase hit : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(0.25), thrower::enemy)) {
            hit.attackEntityFrom(DamageSource.causeIndirectMagicDamage(this, thrower), DAMAGE);
            burst();
            return;
        }
    }

    private void burst() {
        if (world instanceof WorldServer)
            ((WorldServer) world).spawnParticle(EnumParticleTypes.END_ROD, posX, posY, posZ, 14, 0.15, 0.15, 0.15, 0.06);
        playSound(SoundEvents.BLOCK_NOTE_BELL, 0.5F, 1.6F);
        setDead();
    }

    private <T extends Entity> T find(UUID id, Class<T> type) {
        if (!(world instanceof WorldServer)) return null;
        Entity e = ((WorldServer) world).getEntityFromUuid(id);
        return type.isInstance(e) ? type.cast(e) : null;
    }

    @Override public boolean isInRangeToRenderDist(double distance) { return distance < 64 * 64; }
    @Override public boolean canBeCollidedWith() { return false; }

    @Override protected void readEntityFromNBT(NBTTagCompound tag) {
        if (tag.hasUniqueId("Thrower")) throwerId = tag.getUniqueId("Thrower");
        if (tag.hasUniqueId("Target")) targetId = tag.getUniqueId("Target");
        ticksExisted = tag.getInteger("Age");
    }

    @Override protected void writeEntityToNBT(NBTTagCompound tag) {
        if (thrower != null) tag.setUniqueId("Thrower", thrower.getUniqueID());
        if (target != null) tag.setUniqueId("Target", target.getUniqueID());
        tag.setInteger("Age", ticksExisted);
    }
}
