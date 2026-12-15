package studio.osx2.necrocraft;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Player projectile, not the boss's transient fork. Owns the recovery stack only while in flight. */
public final class EntityPlayerKingFork extends EntityThrowable {
    private ItemStack carried=ItemStack.EMPTY;
    private boolean settled;
    private int flightAge;

    public EntityPlayerKingFork(World world){super(world);}

    EntityPlayerKingFork(World world,EntityLivingBase thrower,ItemStack carried){
        super(world,thrower);
        this.carried=carried;
    }

    @Override protected float getGravityVelocity(){return .04F;}

    @Override public void onUpdate(){
        if(!world.isRemote&&(settled||++flightAge>=160||posY<1)){
            settled=true;
            dropOnce(posX,Math.max(1,posY),posZ);
            return;
        }
        super.onUpdate();
    }

    @Override protected void onImpact(RayTraceResult result){
        if(world.isRemote||settled)return;
        // Settle before the damage event: callbacks must not apply a second hit or recovery.
        settled=true;
        EntityLivingBase thrower=getThrower();
        if(result.entityHit instanceof EntityLiving&&result.entityHit!=thrower){
            result.entityHit.attackEntityFrom(new EntityDamageSourceIndirect("thrown",this,thrower).setProjectile(),8F);
        }
        Vec3d hit=result.hitVec;
        if(hit!=null&&result.typeOfHit==RayTraceResult.Type.BLOCK&&result.sideHit!=null)
            hit=hit.addVector(result.sideHit.getFrontOffsetX()*.24,result.sideHit.getFrontOffsetY()*.24,result.sideHit.getFrontOffsetZ()*.24);
        if(hit!=null)setPosition(hit.x,hit.y,hit.z);
        dropOnce(posX,Math.max(1,posY),posZ);
    }

    private void dropOnce(double x,double y,double z){
        if(carried.isEmpty()){setDead();return;}
        EntityItem drop=new EntityItem(world,x,y,z,carried.copy());
        // Ordinary inventory collision picks this up and leaves it intact when inventory is full.
        drop.setPickupDelay(10);
        drop.motionX=drop.motionZ=0;
        drop.motionY=.08;
        if(world.spawnEntity(drop)){
            carried=ItemStack.EMPTY;
            setDead();
        }else{
            // A cancelled spawn does not eat the item, and retrying cannot damage again.
            motionX=motionY=motionZ=0;
            velocityChanged=true;
        }
    }

    @Override public void writeEntityToNBT(NBTTagCompound tag){
        super.writeEntityToNBT(tag);
        if(!carried.isEmpty())tag.setTag("CarriedFork",carried.writeToNBT(new NBTTagCompound()));
        tag.setBoolean("ForkSettled",settled);
        tag.setInteger("ForkFlight",flightAge);
    }

    @Override public void readEntityFromNBT(NBTTagCompound tag){
        super.readEntityFromNBT(tag);
        ItemStack stored=new ItemStack(tag.getCompoundTag("CarriedFork"));
        carried=stored.getItem()==GoblinKingForkItem.INSTANCE?stored:ItemStack.EMPTY;
        if(!carried.isEmpty())carried.setCount(1);
        settled=tag.getBoolean("ForkSettled");
        flightAge=Math.max(0,tag.getInteger("ForkFlight"));
    }
}
