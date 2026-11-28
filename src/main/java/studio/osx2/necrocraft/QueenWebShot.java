package studio.osx2.necrocraft;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class QueenWebShot extends EntityThrowable {
    private EntityPlayerMP target;
    private EntitySpiderQueen queen;
    private QueenVariant variant = QueenVariant.CRIMSON;

    public QueenWebShot(World world) {
        super(world);
        setNoGravity(true);
    }

    QueenWebShot(World world, EntitySpiderQueen queen, EntityPlayerMP target) {
        this(world, queen, target, QueenVariant.CRIMSON);
    }

    QueenWebShot(World world, EntitySpiderQueen queen, EntityPlayerMP target, QueenVariant variant) {
        super(world, queen);
        setNoGravity(true);
        this.queen = queen;
        this.target = target;
        this.variant = variant;
        Vec3d direction = aim().subtract(queen.getPositionVector()).normalize();
        setPosition(queen.posX + direction.x * (queen.width * .53), queen.posY + queen.height * .56,
                queen.posZ + direction.z * (queen.width * .53));
        turn();
    }

    private Vec3d aim() { return target.getPositionVector().addVector(0, .72, 0); }

    private void turn() {
        Vec3d course = aim().subtract(getPositionVector()).normalize().scale(variant == QueenVariant.CRIMSON ? 1.85 : 1.27);
        motionX = course.x;
        motionY = course.y;
        motionZ = course.z;
    }

    @Override public void onUpdate() {
        if (!world.isRemote) {
            if (queen == null || !queen.fighting() || target == null || target.world != world
                    || !target.isEntityAlive() || target.isCreative() || target.isSpectator() || !queen.canFightAt(target)
                    || ticksExisted > 23) {
                setDead();
                return;
            }
            if (variant == QueenVariant.CRIMSON) turn();
            if (variant != QueenVariant.CRIMSON && ticksExisted % 2 == 0) {
                ((WorldServer) world).spawnParticle(variant == QueenVariant.VOID ? EnumParticleTypes.PORTAL : EnumParticleTypes.SMOKE_NORMAL,
                        posX, posY, posZ, 3, .10, .10, .10, .035);
            }
        }
        super.onUpdate();
    }

    @Override protected void onImpact(RayTraceResult hit) {
        if (world.isRemote) return;
        if (hit.entityHit == target && target != null && queen != null && queen.canFightAt(target)) {
            if (variant != QueenVariant.CRIMSON) {
                QueenVariantCombat.webHit((WorldServer) world, target, variant);
                setDead();
                return;
            }
            BlockPos feet = target.getPosition();
            if (queen.isQaBoss()) {
                WorldServer server = (WorldServer) world;
                if (!LairEntranceData.intersectsExisting(server, new AxisAlignedBB(feet))) {
                    QueenWeb.placeQaWeb(server, feet, queen.getUniqueID());
                }
            } else if (world.isAirBlock(feet)) {
                world.setBlockState(feet, QueenWeb.BLOCK.getDefaultState(), 3);
            }
        }
        setDead();
    }

    @Override public boolean writeToNBTOptional(NBTTagCompound data) { return false; }
}
