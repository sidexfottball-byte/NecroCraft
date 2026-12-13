package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** The hunters' own effects, drawn by hand on the client: a flying bolt, a ring of healing, a blade arc, a shock. */
public final class EntityMercFx extends Entity {
    public static final int BOLT = 0, HEAL = 1, SLASH = 2, BASH = 3;
    private static final DataParameter<Integer> KIND = EntityDataManager.createKey(EntityMercFx.class, DataSerializers.VARINT);

    private EntityLivingBase thrower, target;
    private float damage;

    public EntityMercFx(World world) {
        super(world);
        setSize(.3F, .3F);
        noClip = true;
    }

    public int kind() { return dataManager.get(KIND); }

    static void show(World world, int kind, EntityLivingBase at) {
        EntityMercFx fx = new EntityMercFx(world);
        fx.dataManager.set(KIND, kind);
        fx.setLocationAndAngles(at.posX, at.posY, at.posZ, at.rotationYaw, 0);
        world.spawnEntity(fx);
    }

    static void bolt(EntityLivingBase from, EntityLivingBase to, float damage) {
        EntityMercFx fx = new EntityMercFx(from.world);
        fx.thrower = from;
        fx.target = to;
        fx.damage = damage;
        Vec3d out = Vec3d.fromPitchYaw(0, from.rotationYaw);
        fx.setLocationAndAngles(from.posX + out.x * .8, from.posY + 1.7, from.posZ + out.z * .8, from.rotationYaw, 0);
        fx.aim(.55);
        from.world.spawnEntity(fx);
        from.world.playSound(null, from.posX, from.posY, from.posZ, SoundEvents.ENTITY_ILLAGER_CAST_SPELL,
                from.getSoundCategory(), .7F, 1.6F);
    }

    private void aim(double speed) {
        Vec3d way = target.getPositionVector().addVector(0, target.height * .6, 0).subtract(getPositionVector()).normalize().scale(speed);
        motionX = way.x;
        motionY = way.y;
        motionZ = way.z;
        velocityChanged = true;
    }

    @Override protected void entityInit() { dataManager.register(KIND, BOLT); }

    @Override public void onUpdate() {
        super.onUpdate();
        if (kind() != BOLT) {
            if (ticksExisted > (kind() == HEAL ? 20 : 8)) setDead();
            return;
        }
        if (!world.isRemote) {
            if (target == null || !target.isEntityAlive() || ticksExisted > 60) {
                setDead();
                return;
            }
            if (ticksExisted < 24) aim(.6);
            if (getEntityBoundingBox().grow(.2).intersects(target.getEntityBoundingBox())) {
                boolean player = target instanceof net.minecraft.entity.player.EntityPlayer;
                if (!player) target.hurtResistantTime = 0;
                target.attackEntityFrom(DamageSource.causeIndirectMagicDamage(this, thrower), player ? damage * .6F : damage);
                setDead();
                return;
            }
            if (world.getBlockState(getPosition()).getMaterial().blocksMovement()) {
                setDead();
                return;
            }
        }
        setPosition(posX + motionX, posY + motionY, posZ + motionZ);
    }

    @Override public boolean writeToNBTOptional(NBTTagCompound tag) { return false; }

    @Override protected void readEntityFromNBT(NBTTagCompound tag) {}

    @Override protected void writeEntityToNBT(NBTTagCompound tag) {}
}
