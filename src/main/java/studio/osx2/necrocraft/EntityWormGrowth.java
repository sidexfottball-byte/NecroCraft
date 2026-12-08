package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/** A growth on the wall of the worm's stomach, or its heart. The heart cannot be hurt while a growth lives. */
public final class EntityWormGrowth extends EntityLiving {
    private static final DataParameter<Boolean> HEART = EntityDataManager.createKey(EntityWormGrowth.class, DataSerializers.BOOLEAN);

    public EntityWormGrowth(World world) {
        super(world);
        setSize(1.4F, 1.5F);
        setNoGravity(true);
        enablePersistence();
    }

    EntityWormGrowth(World world, boolean heart) {
        this(world);
        dataManager.set(HEART, heart);
        shape();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(heart ? 60 : 24);
        setHealth(getMaxHealth());
    }

    @Override protected void entityInit() {
        super.entityInit();
        dataManager.register(HEART, false);
    }

    public boolean heart() { return dataManager.get(HEART); }

    private void shape() {
        if (heart()) setSize(2.2F, 2.4F);
    }

    @Override public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (HEART.equals(key)) shape();
    }

    @Override public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setBoolean("Heart", heart());
    }

    @Override public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        dataManager.set(HEART, compound.getBoolean("Heart"));
    }

    @Override public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source != DamageSource.OUT_OF_WORLD && !(source.getTrueSource() instanceof EntityPlayer)) return false;
        if (!world.isRemote && heart() && source != DamageSource.OUT_OF_WORLD && guarded()) {
            playSound(SoundEvents.BLOCK_ANVIL_PLACE, .6F, .5F);
            return false;
        }
        return super.attackEntityFrom(source, amount);
    }

    /** True while any growth of this gut lives. */
    private boolean guarded() {
        WormStomach.load(world, posX - WormStomach.LENGTH, posX);
        return !world.getEntitiesWithinAABB(EntityWormGrowth.class, getEntityBoundingBox().grow(WormStomach.LENGTH, 16, 24),
                other -> other != this && !other.heart() && other.isEntityAlive()).isEmpty();
    }

    @Override public void onUpdate() {
        super.onUpdate();
        motionX = motionY = motionZ = 0;
        if (heart() && ticksExisted % 20 == 0) playSound(SoundEvents.BLOCK_NOTE_BASEDRUM, 2F, .5F);
    }

    @Override public void move(MoverType type, double x, double y, double z) {}
    @Override public void knockBack(Entity entity, float strength, double x, double z) {}
    @Override public boolean canBePushed() { return false; }
    @Override protected void collideWithNearbyEntities() {}
    @Override protected void collideWithEntity(Entity entity) {}
    @Override protected boolean canDespawn() { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_SLIME_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SLIME_DEATH; }
}
