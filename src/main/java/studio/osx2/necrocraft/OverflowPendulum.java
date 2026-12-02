package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class OverflowPendulum extends Entity {
    public static final float LENGTH=9.2F;
    public static final float LIFT=1F;
    private final java.util.Map<EntityPlayer,Long> lastHit=new java.util.WeakHashMap<>();
    private static final DataParameter<Integer> TRACK=EntityDataManager.createKey(OverflowPendulum.class,DataSerializers.VARINT);

    public OverflowPendulum(World world) {
        super(world);
        setSize(.25F,.25F);
        setNoGravity(true);
        ignoreFrustumCheck=true;
    }

    OverflowPendulum(World world,BlockPos pivot,EnumFacing forward,int row) {
        this(world);
        dataManager.set(TRACK,row*4+forward.getHorizontalIndex());
        setPosition(pivot.getX()+.5,pivot.getY(),pivot.getZ()+.5);
    }

    @Override protected void entityInit() {dataManager.register(TRACK,0);}

    public int lane() {return dataManager.get(TRACK)/4;}
    public EnumFacing forward() {return EnumFacing.getHorizontal(dataManager.get(TRACK)%4);}
    public double angle(double time) {
        double period=96-lane()*8;
        return .64*Math.sin(((time+lane()*24)%period)*Math.PI*2/period);
    }

    private Vec3d weight(double angle) {
        EnumFacing right=forward().rotateY();
        double side=LENGTH*Math.sin(angle);
        return new Vec3d(posX+side*right.getFrontOffsetX(),posY+LIFT-LENGTH*Math.cos(angle),posZ+side*right.getFrontOffsetZ());
    }

    @Override public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) return;
        long time=world.getTotalWorldTime();
        Vec3d center=weight(angle(time)), previous=weight(angle(time-1));
        AxisAlignedBB hit=new AxisAlignedBB(center.x,center.y,center.z,previous.x,previous.y,previous.z).grow(.88,.77,.88);
        for (EntityPlayer player : world.getEntitiesWithinAABB(EntityPlayer.class,hit,
                p->p.isEntityAlive() && !p.isCreative() && !p.isSpectator())) {
            if (lastHit.getOrDefault(player,0L)>time) continue;
            lastHit.put(player,time+12);
            player.attackEntityFrom(DamageSource.GENERIC,4F);
            Vec3d travel=center.subtract(previous);
            Vec3d shove=new Vec3d(travel.x,0,travel.z).normalize().scale(1.05);
            player.addVelocity(shove.x,.30,shove.z);
            if (player instanceof net.minecraft.entity.player.EntityPlayerMP) {
                ((net.minecraft.entity.player.EntityPlayerMP)player).connection.sendPacket(
                        new net.minecraft.network.play.server.SPacketEntityVelocity(player));
                player.velocityChanged=false;
            }
            playSound(SoundEvents.BLOCK_ANVIL_HIT,.9F,.6F);
        }
    }

    @Override protected void readEntityFromNBT(NBTTagCompound nbt) {
        dataManager.set(TRACK,Math.max(0,Math.min(11,nbt.getInteger("Track"))));
    }
    @Override protected void writeEntityToNBT(NBTTagCompound nbt) {nbt.setInteger("Track",dataManager.get(TRACK));}
}
