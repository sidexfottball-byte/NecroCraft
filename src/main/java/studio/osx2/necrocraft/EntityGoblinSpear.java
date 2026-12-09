package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;

/** The warrior's spear in the air and then in the ground, where it waits to be fetched. It is not saved. */
public final class EntityGoblinSpear extends Entity implements IEntityAdditionalSpawnData {
    private static final DataParameter<Boolean> STUCK = EntityDataManager.createKey(EntityGoblinSpear.class, DataSerializers.BOOLEAN);
    private static final double GRAVITY = .04;
    private EntityGoblinWarrior thrower;
    private int age;
    /** The way the point looks, kept after it has stopped. */
    public float heading, slope;

    public EntityGoblinSpear(World world) {
        super(world);
        setSize(.3F, .3F);
    }

    EntityGoblinSpear(EntityGoblinWarrior thrower, EntityLivingBase target) {
        this(thrower.world);
        this.thrower = thrower;
        setPosition(thrower.posX, thrower.posY + 1.2, thrower.posZ);
        double dx = target.posX - posX, dz = target.posZ - posZ;
        double flat = Math.max(.1, Math.sqrt(dx * dx + dz * dz));
        // Fast enough to be dodged by a step aside, aimed with the drop in mind and not quite exactly.
        double speed = .95, ticks = flat / speed;
        double dy = target.posY + target.height * .55 - posY;
        motionX = dx / flat * speed + rand.nextGaussian() * .03;
        motionZ = dz / flat * speed + rand.nextGaussian() * .03;
        motionY = dy / ticks + GRAVITY * ticks / 2 + rand.nextGaussian() * .02;
        face();
    }

    @Override protected void entityInit() { dataManager.register(STUCK, false); }

    public boolean stuck() { return dataManager.get(STUCK); }

    private void face() {
        heading = (float) Math.toDegrees(Math.atan2(motionX, motionZ));
        slope = (float) Math.toDegrees(Math.atan2(motionY, MathHelper.sqrt(motionX * motionX + motionZ * motionZ)));
    }

    @Override public void onUpdate() {
        super.onUpdate();
        age++;
        if (!world.isRemote && (age > 600 || thrower == null || thrower.isDead || posY < -10)) {
            setDead();
            return;
        }
        if (stuck()) {
            motionX = motionY = motionZ = 0;
            return;
        }
        Vec3d from = new Vec3d(posX, posY, posZ), to = from.addVector(motionX, motionY, motionZ);
        RayTraceResult wall = world.rayTraceBlocks(from, to, false, true, false);
        if (wall != null) to = wall.hitVec;
        if (!world.isRemote) {
            AxisAlignedBB path = getEntityBoundingBox().expand(motionX, motionY, motionZ).grow(.3);
            for (EntityLivingBase victim : world.getEntitiesWithinAABB(EntityLivingBase.class, path)) {
                if (victim instanceof EntityGoblin && thrower.sameSide((EntityGoblin) victim) || !victim.isEntityAlive() || !victim.canBeCollidedWith()
                        || victim.getEntityBoundingBox().grow(.2).calculateIntercept(from, to) == null) continue;
                hit(victim);
                return;
            }
        }
        if (wall != null) {
            setPosition(to.x, to.y, to.z);
            stop();
            return;
        }
        face();
        setPosition(to.x, to.y, to.z);
        motionY -= GRAVITY;
    }

    private void hit(EntityLivingBase victim) {
        float damage = 6;
        if (victim.attackEntityFrom(new EntityDamageSourceIndirect("thrown", this, thrower).setProjectile(), damage))
            victim.knockBack(this, .4F, -motionX, -motionZ);
        // It glances off and drops at the feet of the one it struck.
        setPosition(victim.posX - motionX * .6, victim.posY, victim.posZ - motionZ * .6);
        slope = -70;
        stop();
    }

    private void stop() {
        if (world.isRemote) return;
        motionX = motionY = motionZ = 0;
        velocityChanged = true;
        dataManager.set(STUCK, true);
        playSound(SoundEvents.ENTITY_ARROW_HIT, 1F, .7F);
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
        face();
    }

    @Override protected void readEntityFromNBT(NBTTagCompound tag) {}

    @Override protected void writeEntityToNBT(NBTTagCompound tag) {}

    @Override public boolean writeToNBTOptional(NBTTagCompound tag) { return false; }
}
