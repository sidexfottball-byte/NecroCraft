package studio.osx2.necrocraft;

import io.netty.buffer.ByteBuf;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;

public final class QueenAcidShot extends Entity implements IEntityAdditionalSpawnData {
    static final ResourceLocation ID = new ResourceLocation(NecroCraft.ID, "queen_acid_shot");
    private EntitySpiderQueen queen;
    private BlockPos intendedBlock;
    private Vec3d plagueAim;
    private net.minecraft.entity.EntityLivingBase lockedVictim;
    private int flightLimit=20;
    private EntitySpiderQueen.AcidTarget intendedCover;

    public QueenAcidShot(World world) {
        super(world);
        setSize(.28F, .28F);
        setNoGravity(true);
        noClip = true;
    }

    QueenAcidShot(WorldServer world, EntitySpiderQueen queen, Vec3d mouth, Vec3d aim,
                  BlockPos intendedBlock, EntitySpiderQueen.AcidTarget intendedCover) {
        this(world);
        this.queen = queen;
        this.intendedBlock = intendedBlock;
        this.intendedCover = intendedCover;
        launch(mouth, aim);
    }

    QueenAcidShot(WorldServer world, EntitySpiderQueen queen, Vec3d mouth, Vec3d aim) {
        this(world);
        this.queen = queen;
        plagueAim = aim;
        launch(mouth, aim);
    }

    QueenAcidShot(WorldServer world, EntitySpiderQueen queen, Vec3d mouth, Vec3d aim,
                 net.minecraft.entity.EntityLivingBase lockedVictim) {
        this(world,queen,mouth,aim);
        this.lockedVictim=lockedVictim;
    }

    QueenAcidShot(WorldServer world, EntitySpiderQueen queen, Vec3d mouth, Vec3d aim,int flightLimit) {
        this(world,queen,mouth,aim);
        this.flightLimit=flightLimit;
    }

    private void launch(Vec3d mouth, Vec3d aim) {
        setPosition(mouth.x, mouth.y, mouth.z);
        Vec3d course = aim.subtract(mouth).normalize().scale(1.48);
        motionX = course.x;
        motionY = course.y;
        motionZ = course.z;
    }

    @Override public void onUpdate() {
        super.onUpdate();
        Vec3d start = getPositionVector();
        Vec3d end = start.addVector(motionX, motionY, motionZ);
        boolean reached = plagueAim != null && (plagueAim.x - end.x) * motionX
                + (plagueAim.y - end.y) * motionY + (plagueAim.z - end.z) * motionZ <= 0;
        if (reached) end = plagueAim;
        if (!world.isRemote && (queen == null || !queen.fighting() || ticksExisted > flightLimit
                || !world.isBlockLoaded(new BlockPos(end)))) {
            setDead();
            return;
        }
        RayTraceResult collision = world.rayTraceBlocks(start, end, false, true, false);
        if (collision != null && collision.typeOfHit == RayTraceResult.Type.BLOCK) {
            if (!world.isRemote && plagueAim != null) {
                Vec3d impact = collision.hitVec.add(new Vec3d(collision.sideHit.getDirectionVec()).scale(.08));
                queen.variantAcidImpact(impact,lockedVictim);
                setDead();
                return;
            }
            if (!world.isRemote) splash((WorldServer) world, collision);
            setPosition(collision.hitVec.x, collision.hitVec.y, collision.hitVec.z);
            motionX = motionY = motionZ = 0;
            if (!world.isRemote) setDead();
            return;
        }
        if (reached) {
            if (!world.isRemote) queen.variantAcidImpact(plagueAim,lockedVictim);
            setDead();
            return;
        }
        if (world.isRemote) trail(start, end);
        setPosition(end.x, end.y, end.z);
    }

    private void trail(Vec3d start, Vec3d end) {
        Vec3d path = end.subtract(start);
        for (int i = 0; i < 5; i++) {
            Vec3d point = start.add(path.scale((i + rand.nextDouble()) / 5D));
            double jitter = .14 + .04 * (i % 2);
            world.spawnParticle(EnumParticleTypes.REDSTONE, point.x + rand.nextGaussian() * jitter,
                    point.y + rand.nextGaussian() * .09, point.z + rand.nextGaussian() * jitter,
                    .22, .90, .06);
            if (i % 2 == 0) {
                world.spawnParticle(EnumParticleTypes.SLIME, point.x, point.y, point.z,
                        -motionX * .14 + rand.nextGaussian() * .06, -.09, -motionZ * .14 + rand.nextGaussian() * .06);
            }
        }
    }

    private void splash(WorldServer server, RayTraceResult collision) {
        BlockPos block = collision.getBlockPos();
        int debris = Block.getStateId(server.getBlockState(block));
        boolean corroded = block.equals(intendedBlock) && queen.corrode(server, block, intendedCover);
        Vec3d outward = new Vec3d(collision.sideHit.getDirectionVec());
        Vec3d face = collision.hitVec.add(outward.scale(.09));
        server.playSound(null, block, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS,
                corroded ? .80F : .34F, corroded ? .82F : 1.35F);
        if (corroded) {
            server.playSound(null, block, SoundEvents.BLOCK_SLIME_FALL, SoundCategory.BLOCKS, .61F, .79F);
            server.spawnParticle(EnumParticleTypes.BLOCK_CRACK, face.x, face.y, face.z, 16, .27, .24, .27, .14, debris);
            server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, face.x, face.y + .16, face.z, 8, .25, .15, .25, .03);
        }
        server.spawnParticle(EnumParticleTypes.SLIME, face.x, face.y, face.z, corroded ? 38 : 19,
                .17 + .20 * (1 - Math.abs(outward.x)), .28, .17 + .20 * (1 - Math.abs(outward.z)), .13);
        for (int i = 0; i < (corroded ? 18 : 10); i++) {
            Vec3d mist = face.addVector(rand.nextGaussian() * .26, rand.nextDouble() * .43, rand.nextGaussian() * .26);
            server.spawnParticle(EnumParticleTypes.SPELL_MOB, mist.x, mist.y, mist.z, 0, .36, .94, .10, 1);
        }
    }

    @Override public void writeSpawnData(ByteBuf buffer) {
        buffer.writeDouble(motionX);
        buffer.writeDouble(motionY);
        buffer.writeDouble(motionZ);
    }

    @Override public void readSpawnData(ByteBuf buffer) {
        motionX = buffer.readDouble();
        motionY = buffer.readDouble();
        motionZ = buffer.readDouble();
    }

    @Override protected void entityInit() {}
    @Override public boolean writeToNBTOptional(NBTTagCompound data) { return false; }
    @Override protected void readEntityFromNBT(NBTTagCompound data) { setDead(); }
    @Override protected void writeEntityToNBT(NBTTagCompound data) {}
}
