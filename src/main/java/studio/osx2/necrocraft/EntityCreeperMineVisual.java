package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import java.lang.ref.WeakReference;

public final class EntityCreeperMineVisual extends Entity {
    private WeakReference<EntityCreeper> creeper;
    private EntityPlayerMP owner;

    public EntityCreeperMineVisual(World world) {
        super(world);
        setSize(.8F, .8F);
        setNoGravity(true);
        noClip = true;
    }

    void prepare(EntityCreeper creeper, EntityPlayerMP owner) {
        this.creeper = new WeakReference<>(creeper);
        this.owner = owner;
        setPosition(creeper.posX, creeper.posY, creeper.posZ);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) return;
        EntityCreeper source = creeper == null ? null : creeper.get();
        if (source == null || owner == null || !CreeperSkills.active(owner, source) || source.world != world
                || !CreeperMineSkill.armed(source)) setDead();
    }

    @Override
    public boolean writeToNBTOptional(NBTTagCompound nbt) { return false; }

    @Override
    protected void entityInit() {}

    @Override
    protected void readEntityFromNBT(NBTTagCompound nbt) { setDead(); }

    @Override
    protected void writeEntityToNBT(NBTTagCompound nbt) {}
}
