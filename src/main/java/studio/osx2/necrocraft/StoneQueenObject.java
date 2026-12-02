package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class StoneQueenObject extends Entity {
    public static final int JOINT = 0, THREAD = 1, ROCK = 2, THROWN_ROCK = 3;
    private static final DataParameter<Integer> KIND = EntityDataManager.createKey(StoneQueenObject.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> QUEEN = EntityDataManager.createKey(StoneQueenObject.class, DataSerializers.VARINT);
    private EntitySpiderQueen owner;
    private StoneQueenCombat fight;

    public StoneQueenObject(World world) {
        super(world);
        setSize(.66F, .66F);
        setNoGravity(true);
        noClip = true;
    }

    StoneQueenObject(EntitySpiderQueen queen, StoneQueenCombat fight, int kind, Vec3d center) {
        this(queen.world);
        owner = queen;
        this.fight = fight;
        dataManager.set(QUEEN, queen.getEntityId());
        dataManager.set(KIND, kind);
        at(center);
    }

    @Override protected void entityInit() {
        dataManager.register(KIND, ROCK);
        dataManager.register(QUEEN, -1);
    }

    public int kind() { return dataManager.get(KIND); }
    public Entity queen() { return world.getEntityByID(dataManager.get(QUEEN)); }
    void detach() { dataManager.set(KIND, THROWN_ROCK); }
    void at(Vec3d center) { setPosition(center.x, center.y - height / 2, center.z); }
    Vec3d center() { return getPositionVector().addVector(0, height / 2, 0); }
    boolean jointOf(Entity entity) { return owner == entity && kind() == JOINT && isEntityAlive(); }

    @Override public boolean canBeCollidedWith() { return !isDead && (kind() == JOINT || kind() == THREAD); }
    @Override public boolean canBePushed() { return false; }

    @Override public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote && (owner == null || !owner.isEntityAlive() || owner.world != world
                || queen() != owner || ticksExisted > 140)) setDead();
    }

    @Override public boolean attackEntityFrom(DamageSource source, float damage) {
        if (world.isRemote || fight == null || isDead || damage <= 0 || !canBeCollidedWith()
                || !(source.getTrueSource() instanceof EntityPlayerMP)
                || source.getImmediateSource() != source.getTrueSource()) return false;
        EntityPlayerMP player = (EntityPlayerMP) source.getTrueSource();
        if (!owner.combatant(player) || !owner.partyContains(player) || player.getDistanceSq(this) > 25) return false;
        if (kind() == THREAD && !(player.getHeldItemMainhand().getItem() instanceof ItemSword)) return false;
        return fight.interrupt(this);
    }

    @Override public boolean writeToNBTOptional(NBTTagCompound nbt) { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound nbt) {}
    @Override protected void writeEntityToNBT(NBTTagCompound nbt) {}
}
