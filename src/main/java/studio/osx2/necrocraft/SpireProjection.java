package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class SpireProjection extends Entity {
    private BlockPos origin=BlockPos.ORIGIN;
    private double tx,ty,tz;
    private float yaw,pitch;
    private int lerp, lastFrame;
    public SpireProjection(World world) {
        super(world); setSize(.55f,1.8f); noClip=true; setNoGravity(true);
    }
    void home(BlockPos p) { origin=p.toImmutable(); }
    boolean belongs(BlockPos p) { return origin.equals(p); }
    void frame(double x,double y,double z,float a,float b,boolean crouch) {
        setPositionAndRotation(x,y,z,a,b);setSneaking(crouch);lastFrame=ticksExisted;
    }
    @Override public void onUpdate() {
        super.onUpdate();
        if(world.isRemote && lerp>0) {
            double n=lerp--;
            setPositionAndRotation(posX+(tx-posX)/n,posY+(ty-posY)/n,posZ+(tz-posZ)/n,
                rotationYaw+net.minecraft.util.math.MathHelper.wrapDegrees(yaw-rotationYaw)/(float)n,rotationPitch+(pitch-rotationPitch)/(float)n);
        } else if(!world.isRemote && ticksExisted-lastFrame>5) setDead();
    }
    @Override public void setPositionAndRotationDirect(double x,double y,double z,float a,float b,int steps,boolean teleport) {
        tx=x;ty=y;tz=z;yaw=a;pitch=b;lerp=2;
    }
    @Override protected void entityInit() {}
    @Override public boolean attackEntityFrom(DamageSource source,float amount) {return false;}
    @Override public boolean writeToNBTOptional(NBTTagCompound tag) {return false;}
    @Override protected void readEntityFromNBT(NBTTagCompound tag) {}
    @Override protected void writeEntityToNBT(NBTTagCompound tag) {}
}
