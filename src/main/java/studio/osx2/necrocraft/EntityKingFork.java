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

/**
 * The goblin king's great fork, hurled: tines first and spinning, it strikes the first one in its way and then sticks in the
 * ground, where it stays until the king comes to pull it out. It is not saved; a king without it gets a new one in time.
 */
public final class EntityKingFork extends Entity implements IEntityAdditionalSpawnData {
    private static final DataParameter<Boolean> STUCK = EntityDataManager.createKey(EntityKingFork.class, DataSerializers.BOOLEAN);
    /** How it stands once stuck, sent along so that every client draws it dug in the same way. */
    private static final DataParameter<Float> REST_HEADING = EntityDataManager.createKey(EntityKingFork.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> REST_SLOPE = EntityDataManager.createKey(EntityKingFork.class, DataSerializers.FLOAT);
    private static final double GRAVITY = .025, SPEED = 1.45;
    private EntityGoblinKing thrower;
    private int age;
    /** The way the tines point, kept after it has stopped. */
    public float heading, slope;

    public EntityKingFork(World world) {
        super(world);
        setSize(.6F, .6F);
    }

    EntityKingFork(EntityGoblinKing thrower, EntityLivingBase target) {
        this(thrower.world);
        this.thrower = thrower;
        double yaw = Math.toRadians(thrower.renderYawOffset);
        setPosition(thrower.posX - Math.sin(yaw) * 1.4, thrower.posY + 3.6, thrower.posZ + Math.cos(yaw) * 1.4);
        // Aimed where the target will be, with the drop in mind.
        double dx = target.posX - posX, dz = target.posZ - posZ, flat = Math.max(.1, Math.sqrt(dx * dx + dz * dz)), ticks = flat / SPEED;
        dx += target.motionX * ticks * .8;
        dz += target.motionZ * ticks * .8;
        flat = Math.max(.1, Math.sqrt(dx * dx + dz * dz));
        ticks = flat / SPEED;
        double dy = target.posY + target.height * .5 - posY;
        motionX = dx / flat * SPEED;
        motionZ = dz / flat * SPEED;
        motionY = dy / ticks + GRAVITY * ticks / 2;
        face();
    }

    @Override protected void entityInit() {
        dataManager.register(STUCK, false);
        dataManager.register(REST_HEADING, 0F);
        dataManager.register(REST_SLOPE, -60F);
    }

    public float drawnHeading() { return stuck() ? dataManager.get(REST_HEADING) : heading; }

    public float drawnSlope() { return stuck() ? dataManager.get(REST_SLOPE) : slope; }

    public boolean stuck() { return dataManager.get(STUCK); }

    public int age() { return age; }

    private void face() {
        heading = (float) Math.toDegrees(Math.atan2(motionX, motionZ));
        slope = (float) Math.toDegrees(Math.atan2(motionY, MathHelper.sqrt(motionX * motionX + motionZ * motionZ)));
    }

    @Override public void onUpdate() {
        super.onUpdate();
        age++;
        if (!world.isRemote && (age > 900 || thrower == null || thrower.isDead || posY < -10)) {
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
            AxisAlignedBB path = getEntityBoundingBox().expand(motionX, motionY, motionZ).grow(.5);
            for (EntityLivingBase victim : world.getEntitiesWithinAABB(EntityLivingBase.class, path)) {
                if (victim == thrower || victim instanceof EntityGoblin && Servants.ownerOf(victim) == null || !victim.isEntityAlive()
                        || !victim.canBeCollidedWith() || victim.getEntityBoundingBox().grow(.45).calculateIntercept(from, to) == null) continue;
                hit(victim);
                return;
            }
        }
        if (wall != null) {
            setPosition(to.x, to.y, to.z);
            slope = Math.min(slope, -55);
            stop();
            return;
        }
        face();
        setPosition(to.x, to.y, to.z);
        motionY -= GRAVITY;
    }

    private void hit(EntityLivingBase victim) {
        float damage = thrower.getHealth() < thrower.getMaxHealth() / 2 ? 15 : 12;
        if (victim.attackEntityFrom(new EntityDamageSourceIndirect("thrown", this, thrower).setProjectile(), damage))
            victim.knockBack(this, 1.1F, -motionX, -motionZ);
        // It knocks the one it struck aside and drives into the ground just behind.
        setPosition(victim.posX + motionX * .5, victim.posY, victim.posZ + motionZ * .5);
        slope = -62;
        stop();
    }

    private void stop() {
        if (world.isRemote) return;
        motionX = motionY = motionZ = 0;
        velocityChanged = true;
        dataManager.set(REST_HEADING, heading);
        dataManager.set(REST_SLOPE, slope);
        dataManager.set(STUCK, true);
        playSound(SoundEvents.ENTITY_ZOMBIE_ATTACK_DOOR_WOOD, 1.3F, .55F);
    }

    /** The king pulls it out of the ground. */
    void pulled() {
        playSound(SoundEvents.ENTITY_ITEM_PICKUP, 1.2F, .5F);
        setDead();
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