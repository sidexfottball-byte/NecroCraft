package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.util.Comparator;

public final class EntityMushroomCap extends Entity {
    private static final DataParameter<Float> RADIUS = EntityDataManager.createKey(EntityMushroomCap.class, DataSerializers.FLOAT);
    private EntityPlayerMP owner;
    private BlockPos pad;
    private long expires;
    private double velocity;

    public EntityMushroomCap(World world) {
        super(world);
        setSize(.2F, .15F);
        setNoGravity(true);
        noClip = true;
    }

    @Override
    protected void entityInit() { dataManager.register(RADIUS, .75F); }

    public float radius() { return dataManager.get(RADIUS); }

    void prepare(EntityPlayerMP owner, BlockPos pad, double radius, double height, long expires) {
        this.owner = owner;
        this.pad = pad;
        this.expires = expires;
        velocity = velocityForHeight(height);
        dataManager.set(RADIUS, (float) radius);
        setPosition(pad.getX() + .5, pad.getY(), pad.getZ() + .5);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) return;
        if (owner == null || !owner.isEntityAlive() || owner.isSpectator() || owner.world != world
                || owner.getServer().getPlayerList().getPlayerByUUID(owner.getUniqueID()) != owner
                || world.getTotalWorldTime() >= expires || !world.isBlockLoaded(pad)
                || world.getBlockState(pad).getBlock() != Blocks.AIR || !world.isSideSolid(pad.down(), EnumFacing.UP)) {
            setDead();
            return;
        }
        double radius = radius();
        AxisAlignedBB contact = new AxisAlignedBB(posX - radius, posY - .1, posZ - radius,
                posX + radius, posY + .25, posZ + radius);
        EntityLivingBase target = world.getEntitiesWithinAABB(EntityLivingBase.class, contact, this::eligible)
                .stream().min(Comparator.comparingDouble(this::getDistanceSq)).orElse(null);
        if (target != null) {
            target.motionY = Math.max(target.motionY, velocity);
            target.onGround = false;
            target.fallDistance = 0;
            target.velocityChanged = true;
            playSound(SoundEvents.BLOCK_SLIME_HIT, 1, 1.08F);
            ((WorldServer) world).spawnParticle(EnumParticleTypes.CLOUD, posX, posY + .16, posZ,
                    22, radius * .36, .11, radius * .36, .05);
            setDead();
        }
    }

    private boolean eligible(EntityLivingBase target) {
        if (!target.onGround || !target.isEntityAlive() || target.isRiding() || target.isBeingRidden()
                || Math.abs(target.getEntityBoundingBox().minY - posY) > .18) return false;
        return Math.max(Math.abs(target.posX - posX), Math.abs(target.posZ - posZ)) <= radius()
                && (target == owner || target instanceof EntityLiving && ServantSkills.canControl((EntityLiving) target));
    }

    private static double velocityForHeight(double height) {
        double lower = 0;
        double upper = 4;
        for (int i = 0; i < 14; i++) {
            double guess = (lower + upper) / 2;
            double step = guess;
            double peak = 0;
            while (step > 0) {
                peak += step;
                step = (step - .08) * .98;
            }
            if (peak >= height) upper = guess;
            else lower = guess;
        }
        return upper;
    }

    @Override
    public boolean writeToNBTOptional(NBTTagCompound nbt) { return false; }

    @Override
    protected void writeEntityToNBT(NBTTagCompound nbt) {}

    @Override
    protected void readEntityFromNBT(NBTTagCompound nbt) { setDead(); }
}
