package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class EntityZombieEffect extends Entity {
    public static final byte HAND = 0;
    public static final byte CORPSE = 1;
    public static final byte GRAVE_HAND = 2;
    private static final DataParameter<Byte> KIND = EntityDataManager.createKey(EntityZombieEffect.class, DataSerializers.BYTE);
    private long expires;
    private long holdDuration;
    private EntityZombie caster;
    private EntityLiving target;

    public EntityZombieEffect(World world) {
        super(world);
        setSize(.25F, .25F);
        noClip = true;
        setNoGravity(true);
    }

    @Override
    protected void entityInit() { dataManager.register(KIND, HAND); }

    public byte kind() { return dataManager.get(KIND); }

    void place(byte kind, double x, double y, double z, float yaw, long duration) {
        dataManager.set(KIND, kind);
        setLocationAndAngles(x, y, z, yaw, 0);
        expires = world.getTotalWorldTime() + duration;
    }

    void launch(EntityZombie caster, EntityLiving target, long holdDuration) {
        this.caster = caster;
        this.target = target;
        this.holdDuration = holdDuration;
        place(HAND, caster.posX, caster.posY + caster.getEyeHeight(), caster.posZ, caster.rotationYaw,
                NecroCraftConfig.ZOMBIE_SKILLS.handLifetimeTicks);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) return;
        if (world.getTotalWorldTime() >= expires) {
            setDead();
        } else if (kind() == HAND) {
            followTarget();
        }
    }

    private void followTarget() {
        if (caster == null || !caster.isEntityAlive() || caster.world != world || target.world != world
                || world.getEntityByID(target.getEntityId()) != target || !ServantSkills.canControl(target)) {
            setDead();
            return;
        }
        Vec3d start = getPositionVector();
        Vec3d delta = SkeletonArrowSkills.middle(target).subtract(start);
        double speed = NecroCraftConfig.ZOMBIE_SKILLS.handSpeed;
        boolean reached = delta.lengthSquared() <= speed * speed;
        Vec3d end = start.add(reached ? delta : delta.normalize().scale(speed));
        if (world.rayTraceBlocks(start, end, false, true, false) != null) {
            setDead();
        } else if (reached) {
            PinArrowSkill.hold(target, holdDuration);
            setDead();
        } else {
            setPosition(end.x, end.y, end.z);
        }
    }

    @Override
    public boolean writeToNBTOptional(NBTTagCompound nbt) { return false; }

    @Override
    protected void writeEntityToNBT(NBTTagCompound nbt) {}

    @Override
    protected void readEntityFromNBT(NBTTagCompound nbt) { setDead(); }
}
