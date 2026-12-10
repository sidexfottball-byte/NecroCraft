package studio.osx2.necrocraft;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Transit-only car. A docked car remains a normal walkable block floor. */
public final class EntityGoblinHoist extends Entity {
    BlockPos origin;
    boolean unloading;
    private double networkY;
    private int lerp;

    public EntityGoblinHoist(World world){
        super(world);
        setSize(3,1);
        setNoGravity(true);
    }
    EntityGoblinHoist(World world,BlockPos a,double floor){
        this(world);
        origin=a;
        BlockPos at=GoblinMineLift.plate(a,0);
        setPosition(at.getX()+.5,floor+1,at.getZ()+.5);
    }
    @Override protected void entityInit(){}
    @Override public boolean shouldRiderSit(){return false;}
    @Override public boolean canRiderInteract(){return true;}
    @Override public boolean canBePushed(){return false;}
    @Override protected boolean canFitPassenger(Entity e){return getPassengers().size()<9;}
    @Override public boolean canBeCollidedWith(){return !isDead;}
    @Override public boolean attackEntityFrom(DamageSource source,float amount){return false;}
    @Override public AxisAlignedBB getCollisionBoundingBox(){
        return new AxisAlignedBB(posX-1.5,posY-1,posZ-1.5,posX+1.5,posY,posZ+1.5);
    }
    @Override public AxisAlignedBB getCollisionBox(Entity e){return getCollisionBoundingBox();}
    @Override public boolean processInitialInteract(EntityPlayer player,EnumHand hand){
        if(!world.isRemote&&hand==EnumHand.MAIN_HAND)GoblinMineLiftControl.carInteraction(this,player);
        return true;
    }
    @Override public void updatePassenger(Entity rider){
        if(!isPassenger(rider))return;
        double x=MathHelper.clamp(rider.posX,posX-1.18,posX+1.18);
        double z=MathHelper.clamp(rider.posZ,posZ-1.18,posZ+1.18);
        rider.setPosition(x,posY,z);
        rider.fallDistance=0;
    }
    @Override public void onUpdate(){
        super.onUpdate();
        if(world.isRemote&&lerp>0){
            setPosition(posX,posY+(networkY-posY)/lerp,posZ);
            lerp--;
        }
    }
    @Override @SideOnly(Side.CLIENT)
    public void setPositionAndRotationDirect(double x,double y,double z,float yaw,float pitch,int duration,boolean teleport){
        if(Math.abs(y-posY)>3){setPosition(x,y,z);lerp=0;return;}
        networkY=y;
        lerp=2;
    }
    @Override protected void readEntityFromNBT(NBTTagCompound n){
        if(n.hasKey("HoistOrigin",4))origin=BlockPos.fromLong(n.getLong("HoistOrigin"));
    }
    @Override protected void writeEntityToNBT(NBTTagCompound n){
        if(origin!=null)n.setLong("HoistOrigin",origin.toLong());
    }
    public static IBlockState deckState(int x,int z){return GoblinMineLift.deck(x,z);}
    public static IBlockState chainState(){return GoblinMineLift.LINK;}
    public static int cableTop(){return GoblinMineLift.ROOF-1;}
}
