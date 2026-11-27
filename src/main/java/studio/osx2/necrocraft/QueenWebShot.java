package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class QueenWebShot extends EntityThrowable {
    private EntityPlayerMP target;
    private EntitySpiderQueen queen;

    public QueenWebShot(World world) {
        super(world);
        setNoGravity(true);
    }

    QueenWebShot(World world, EntitySpiderQueen queen, EntityPlayerMP target) {
        super(world, queen);
        setNoGravity(true);
        this.queen = queen;
        this.target = target;
        Vec3d direction = aim().subtract(queen.getPositionVector()).normalize();
        setPosition(queen.posX + direction.x * (queen.width * .53), queen.posY + queen.height * .56,
                queen.posZ + direction.z * (queen.width * .53));
        turn();
    }

    private Vec3d aim() { return target.getPositionVector().addVector(0, .72, 0); }

    private void turn() {
        Vec3d course = aim().subtract(getPositionVector()).normalize().scale(1.85);
        motionX = course.x;
        motionY = course.y;
        motionZ = course.z;
    }

    @Override public void onUpdate() {
        if (!world.isRemote) {
            if (queen == null || !queen.fighting() || target == null || target.world != world
                    || !target.isEntityAlive() || target.isCreative() || target.isSpectator() || ticksExisted > 23) {
                setDead();
                return;
            }
            turn();
        }
        super.onUpdate();
    }

    @Override protected void onImpact(RayTraceResult hit) {
        if (world.isRemote) return;
        if (hit.entityHit == target && target != null) {
            BlockPos feet = target.getPosition();
            if (world.isAirBlock(feet)) world.setBlockState(feet, QueenWeb.BLOCK.getDefaultState(), 3);
        }
        setDead();
    }

    @Override public boolean writeToNBTOptional(NBTTagCompound data) { return false; }
}
