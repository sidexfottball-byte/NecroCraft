package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;

/** The cage off the goblin king's back, thrown in a high arc and tumbling; where it comes down, it shuts whoever is there in. */
public final class EntityKingCage extends Entity implements IEntityAdditionalSpawnData {
    private static final double GRAVITY = .045;
    private EntityGoblinKing thrower;
    private int age;
    /** The tumble, for the drawing. */
    public float spinX, spinZ;

    public EntityKingCage(World world) {
        super(world);
        setSize(1F, 1F);
    }

    EntityKingCage(EntityGoblinKing thrower, EntityLivingBase target) {
        this(thrower.world);
        this.thrower = thrower;
        double yaw = Math.toRadians(thrower.renderYawOffset);
        setPosition(thrower.posX - Math.sin(yaw) * 1.6, thrower.posY + 4.6, thrower.posZ + Math.cos(yaw) * 1.6);
        // A lob, landing where the target will be.
        double dx = target.posX - posX, dz = target.posZ - posZ, flat = Math.max(.1, Math.sqrt(dx * dx + dz * dz));
        double ticks = Math.max(10, flat / .8);
        dx += target.motionX * ticks * .7;
        dz += target.motionZ * ticks * .7;
        motionX = dx / ticks;
        motionZ = dz / ticks;
        motionY = (target.posY - posY) / ticks + GRAVITY * ticks / 2;
    }

    @Override protected void entityInit() {}

    public int age() { return age; }

    @Override public void onUpdate() {
        super.onUpdate();
        age++;
        spinX += 23;
        spinZ += 9;
        if (!world.isRemote && (age > 200 || thrower == null || thrower.isDead || posY < -10)) {
            setDead();
            return;
        }
        Vec3d from = new Vec3d(posX, posY, posZ), to = from.addVector(motionX, motionY, motionZ);
        RayTraceResult ground = world.rayTraceBlocks(from, to, false, true, false);
        if (!world.isRemote) {
            AxisAlignedBB path = getEntityBoundingBox().expand(motionX, motionY, motionZ).grow(.8);
            for (EntityLivingBase victim : world.getEntitiesWithinAABB(EntityLivingBase.class, path)) {
                if (victim == thrower || victim instanceof EntityGoblin && Servants.ownerOf(victim) == null || !victim.isEntityAlive()
                        || !victim.canBeCollidedWith()) continue;
                victim.attackEntityFrom(DamageSource.causeThrownDamage(this, thrower), 5);
                thrower.cageLanded(this, victim);
                setDead();
                return;
            }
            if (ground != null) {
                setPosition(ground.hitVec.x, ground.hitVec.y, ground.hitVec.z);
                thrower.cageLanded(this, null);
                setDead();
                return;
            }
        }
        setPosition(to.x, to.y, to.z);
        motionY -= GRAVITY;
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) { return false; }

    @Override public void writeSpawnData(ByteBuf buffer) {
        buffer.writeDouble(motionX);
        buffer.writeDouble(motionY);
        buffer.writeDouble(motionZ);
    }

    @Override public void readSpawnData(ByteBuf buffer) {
        motionX = buffer.readDouble();
        motionY = buffer.readDouble();
        motionZ = buffer.readDouble();
    }

    @Override protected void readEntityFromNBT(NBTTagCompound tag) {}

    @Override protected void writeEntityToNBT(NBTTagCompound tag) {}

    @Override public boolean writeToNBTOptional(NBTTagCompound tag) { return false; }
}