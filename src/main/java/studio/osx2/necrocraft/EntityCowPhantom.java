package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.Set;
import java.util.UUID;

public final class EntityCowPhantom extends Entity {
    private static final double[] STEP_HEIGHTS = {0, .5, 1, -.5, -1};
    private EntityPlayerMP owner;
    private EntityCow cow;
    private Vec3d forward;
    private double remaining;
    private Set<UUID> hit;

    public EntityCowPhantom(World world) {
        super(world);
        setSize(.85F, 1.35F);
        noClip = true;
        setNoGravity(true);
    }

    void prepare(EntityPlayerMP owner, EntityCow cow, Vec3d start, Vec3d direction, double distance, Set<UUID> hit) {
        this.owner = owner;
        this.cow = cow;
        this.forward = direction;
        this.remaining = distance;
        this.hit = hit;
        setLocationAndAngles(start.x, start.y, start.z, owner.rotationYaw, 0);
    }

    boolean canOccupy(Vec3d point) {
        AxisAlignedBB bounds = getEntityBoundingBox().offset(point.x - posX, point.y - posY, point.z - posZ);
        return world.getWorldBorder().contains(new BlockPos(point))
                && world.isAreaLoaded(new BlockPos(bounds.minX, bounds.minY, bounds.minZ),
                    new BlockPos(bounds.maxX, bounds.maxY, bounds.maxZ), false)
                && !world.collidesWithAnyBlock(bounds);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) return;
        if (owner == null || remaining <= .001 || !CowSkills.available(cow, owner) || cow.world != world) {
            setDead();
            return;
        }
        double step = Math.min(CowSkills.CONFIG.herdSpeed, remaining);
        Vec3d next = getPositionVector().add(forward.scale(step));
        for (double dy : STEP_HEIGHTS) {
            Vec3d candidate = next.addVector(0, dy, 0);
            if (canOccupy(candidate)) {
                AxisAlignedBB swept = getEntityBoundingBox().union(getEntityBoundingBox().offset(
                        candidate.x - posX, candidate.y - posY, candidate.z - posZ));
                setPosition(candidate.x, candidate.y, candidate.z);
                remaining -= step;
                scatter(swept);
                return;
            }
        }
        setDead();
    }

    private void scatter(AxisAlignedBB bounds) {
        Vec3d origin = getPositionVector().addVector(0, .6, 0);
        for (EntityLiving target : world.getEntitiesWithinAABB(EntityLiving.class, bounds.grow(.2), ServantSkills::canControl)) {
            Vec3d targetCenter = target.getPositionVector().addVector(0, target.height * .5, 0);
            if (hit.contains(target.getUniqueID()) || world.rayTraceBlocks(origin, targetCenter, false, true, false) != null) {
                continue;
            }
            hit.add(target.getUniqueID());
            target.getNavigator().clearPath();
            target.knockBack(this, (float) CowSkills.CONFIG.herdKnockback, -forward.x, -forward.z);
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
