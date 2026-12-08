package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/** Bellion's blade coming out of the floor: a ring of warning, then the chain bursts up and sinks back. */
public final class EntityBellionSpike extends Entity {
    /** Ticks of warning, and ticks until it is gone. */
    public static final int WARNING = 14, LIFE = 28;
    private EntityBellion caster;
    private float damage;

    public EntityBellionSpike(World world) {
        super(world);
        setSize(.8F, .1F);
    }

    void cast(EntityBellion caster, float damage) {
        this.caster = caster;
        this.damage = damage;
    }

    @Override protected void entityInit() {}

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) {
            if (ticksExisted < WARNING) for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4 + ticksExisted * .2, reach = 1.4 * (1 - ticksExisted / (double) WARNING * .5);
                world.spawnParticle(EnumParticleTypes.SPELL_WITCH, posX + Math.cos(angle) * reach, posY + .1, posZ + Math.sin(angle) * reach, 0, 0, 0);
            }
            return;
        }
        if (ticksExisted == WARNING) strike();
        if (ticksExisted >= LIFE) setDead();
    }

    private void strike() {
        world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.HOSTILE, 1.4F, .6F);
        ((WorldServer) world).spawnParticle(EnumParticleTypes.DRAGON_BREATH, posX, posY + .5, posZ, 24, .4, .6, .4, .05D);
        if (caster == null || !caster.isEntityAlive()) return;
        for (EntityLivingBase one : world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(1, 0, 1).expand(0, 2.5, 0), caster::prey)) {
            if (!caster.harm(one, damage)) continue;
            one.motionY = .7;
            one.velocityChanged = true;
        }
    }

    @Override public boolean writeToNBTOptional(NBTTagCompound tag) { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound tag) {}
    @Override protected void writeEntityToNBT(NBTTagCompound tag) {}
}
