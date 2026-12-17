package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;

/** The visible tear of a gate, or the way out inside it. It is never saved: GateSystem puts it back from its record. */
public final class EntityGate extends Entity {
    private static final DataParameter<Integer> RANK = EntityDataManager.createKey(EntityGate.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> EXIT = EntityDataManager.createKey(EntityGate.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> RED = EntityDataManager.createKey(EntityGate.class, DataSerializers.BOOLEAN);
    int gateId;

    public EntityGate(World world) {
        super(world);
        setSize(2.2F, 3.2F);
        setNoGravity(true);
        noClip = true;
    }

    void prepare(int id, int rank, boolean exit) {
        gateId = id;
        dataManager.set(RANK, rank);
        dataManager.set(EXIT, exit);
    }

    void red(boolean red) { dataManager.set(RED, red); }

    public boolean red() { return dataManager.get(RED); }

    public int rank() { return GateRules.clamp(dataManager.get(RANK)); }

    public boolean exit() { return dataManager.get(EXIT); }

    /** The way out of the penalty zone: the look of the highest gate, but it leads home. */
    void preparePenalty() {
        gateId = -1;
        dataManager.set(RANK, GateRules.COUNT);
        dataManager.set(EXIT, true);
    }

    public boolean penalty() { return dataManager.get(RANK) >= GateRules.COUNT; }

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) {
            double angle = rand.nextDouble() * Math.PI * 2;
            world.spawnParticle(EnumParticleTypes.PORTAL, posX + Math.cos(angle) * 1.3, posY + rand.nextDouble() * 2.4,
                    posZ + Math.sin(angle) * 1.3, -Math.cos(angle), 0, -Math.sin(angle));
            return;
        }
        if (ticksExisted % 4 != 0) return;
        for (EntityPlayerMP player : world.getEntitiesWithinAABB(EntityPlayerMP.class, getEntityBoundingBox().shrink(.5),
                entity -> entity.isEntityAlive() && !entity.isSpectator())) GateSystem.touch(player, this);
    }

    @Override public boolean writeToNBTOptional(NBTTagCompound nbt) { return false; }

    @Override protected void entityInit() {
        dataManager.register(RANK, 0);
        dataManager.register(EXIT, false);
        dataManager.register(RED, false);
    }

    @Override protected void readEntityFromNBT(NBTTagCompound nbt) {}

    @Override protected void writeEntityToNBT(NBTTagCompound nbt) {}
}
