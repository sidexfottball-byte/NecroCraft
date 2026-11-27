package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

public final class EntityDecoyEgg extends Entity {
    private long expiresAt;

    public EntityDecoyEgg(World world) {
        super(world);
        setSize(0.25F, 0.25F);
        setNoGravity(true);
    }

    void expireAt(long tick) {
        expiresAt = tick;
    }

    boolean isActive() {
        return !isDead && world.getTotalWorldTime() < expiresAt;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote && !isActive()) {
            setDead();
        }
    }

    @Override
    public boolean writeToNBTOptional(NBTTagCompound data) {
        return false;
    }

    @Override
    protected void entityInit() {}

    @Override
    protected void readEntityFromNBT(NBTTagCompound data) {}

    @Override
    protected void writeEntityToNBT(NBTTagCompound data) {}
}
