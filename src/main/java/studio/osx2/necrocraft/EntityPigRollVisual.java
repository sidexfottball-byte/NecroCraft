package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

public final class EntityPigRollVisual extends Entity {
    private EntityPig pig;
    private long until;

    public EntityPigRollVisual(World world) {
        super(world);
        setSize(.9F, .9F);
        setNoGravity(true);
        noClip = true;
    }

    void prepare(EntityPig pig, float yaw, long until) {
        this.pig = pig;
        this.until = until;
        setLocationAndAngles(pig.posX, pig.posY, pig.posZ, yaw, 0);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote && (pig == null || !pig.isEntityAlive() || pig.world != world
                || world.getEntityByID(pig.getEntityId()) != pig || world.getTotalWorldTime() >= until)) {
            setDead();
        }
    }

    @Override
    public boolean writeToNBTOptional(NBTTagCompound nbt) { return false; }

    @Override
    protected void entityInit() {}

    @Override
    protected void writeEntityToNBT(NBTTagCompound nbt) {}

    @Override
    protected void readEntityFromNBT(NBTTagCompound nbt) { setDead(); }
}
