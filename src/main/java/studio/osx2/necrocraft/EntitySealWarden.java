package studio.osx2.necrocraft;

import java.util.List;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Fixed, server-authoritative windup shared only by the three Seal Wardens. */
public abstract class EntitySealWarden extends EntityMob {
    private static final DataParameter<Integer> ACTION=EntityDataManager.createKey(EntitySealWarden.class,DataSerializers.VARINT);
    private static final DataParameter<Float> YAW=EntityDataManager.createKey(EntitySealWarden.class,DataSerializers.FLOAT);
    private EntityLivingBase locked;
    private int rest=18;

    protected EntitySealWarden(World w){super(w);experienceValue=6;}
    @Override protected void entityInit(){
        super.entityInit();
        dataManager.register(ACTION,0);dataManager.register(YAW,0f);
    }

    @Override protected void applyEntityAttributes(){
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(28);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.22);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4);
    }

    @Override protected void initEntityAI(){
        tasks.addTask(0,new EntityAISwimming(this));
        targetTasks.addTask(1,new EntityAINearestAttackableTarget<EntityPlayer>(this,EntityPlayer.class,false));
    }
    @Override public final boolean attackEntityAsMob(Entity target){return false;}

    final boolean enemy(EntityLivingBase e){
        if(e==null||e==this||!e.isEntityAlive()||e.world!=world||isOnSameTeam(e))return false;
        UUID owner=Servants.ownerOf(this);
        if(owner!=null){
            // Treat the standard servant target as the only target eligible for friendly area damage.
            if(e instanceof EntityMercenary&&((EntityMercenary)e).state()==EntityMercenary.HIRED)return false;
            return e==getAttackTarget()&&!(e instanceof EntityPlayer)&&!owner.equals(e.getUniqueID())
                && !owner.equals(Servants.ownerOf(e))&&ServantAi.isAttackable(e);
        }
        java.util.function.Predicate<EntityLivingBase> room=NecromancerTower.retaliationRoom(this);
        if(room!=null && !room.test(e)) return false;
        if(e instanceof EntityPlayer)return !((EntityPlayer)e).isSpectator()&&!((EntityPlayer)e).isCreative();
        if(Servants.ownerOf(e)!=null)return true;
        if(e instanceof EntityMercenary)return ((EntityMercenary)e).state()==EntityMercenary.HIRED;
        return (e==getAttackTarget()||e==locked)&&!(e instanceof EntitySealWarden);
    }

    protected final List<EntityLivingBase> foes(double r){
        return world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(r,3,r),this::enemy);
    }
    protected final boolean strike(EntityLivingBase target,float damage){
        return !world.isRemote&&enemy(target)&&target.attackEntityFrom(DamageSource.causeMobDamage(this),damage);
    }
    protected final boolean clearRay(Vec3d from,Vec3d to){
        RayTraceResult hit=world.rayTraceBlocks(from,to,false,true,false);
        return hit==null||hit.typeOfHit!=RayTraceResult.Type.BLOCK;
    }

    public final int actionTick(){return dataManager.get(ACTION);}
    public final float actionYaw(){return dataManager.get(YAW);}
    protected final Vec3d forward(){
        double yaw=Math.toRadians(actionYaw());return new Vec3d(-Math.sin(yaw),0,Math.cos(yaw));
    }
    protected final Vec3d localRight(){
        double yaw=Math.toRadians(actionYaw());return new Vec3d(-Math.cos(yaw),0,-Math.sin(yaw));
    }

    protected boolean canBegin(EntityLivingBase target){return onGround&&canEntityBeSeen(target);}
    protected abstract double preferredRange();
    protected abstract double castRange();
    protected abstract int castLength();
    protected abstract int recoveryTicks();
    protected abstract void beginCast(EntityLivingBase target);
    protected abstract void castAt(int tick,EntityLivingBase lockedTarget);
    protected void endCast(){}

    @Override protected void updateAITasks(){
        super.updateAITasks();
        EntityLivingBase target=getAttackTarget();
        int t=actionTick();
        if(t==0){
            if(rest>0)rest--;
            java.util.function.Predicate<EntityLivingBase> room=NecromancerTower.retaliationRoom(this);
            if(room!=null) {
                target=DungeonRetaliation.prefer(this,target,room);
                if(getAttackTarget()!=target) setAttackTarget(target);
            }
            if(!enemy(target))return;
            double d=getDistanceSq(target);
            boolean line=canEntityBeSeen(target);
            getLookHelper().setLookPositionWithEntity(target,20,20);
            if(rest>0||d>castRange()*castRange()||!canBegin(target)
                    ||!SpireSealWaves.mayStartCast(this)){
                if((!line||d>preferredRange()*preferredRange())&&ticksExisted%6==0)
                    getNavigator().tryMoveToEntityLiving(target,1);
                else if(line&&d<=preferredRange()*preferredRange())getNavigator().clearPath();
                return;
            }
            locked=target;
            double dx=target.posX-posX,dz=target.posZ-posZ;
            float aim=Math.hypot(dx,dz)<.05?rotationYaw:(float)Math.toDegrees(Math.atan2(-dx,dz));
            dataManager.set(YAW,aim);
            freezeHorizontal();
            beginCast(target);
        } else if(locked==null||!locked.isEntityAlive()||locked.world!=world
                    ||(Servants.ownerOf(this)!=null&&target!=locked)){
            finish();return;
        }
        freezeHorizontal();
        int tick=t+1;
        dataManager.set(ACTION,tick);
        castAt(tick,locked);
        if(tick>=castLength())finish();
    }

    private void freezeHorizontal(){
        getNavigator().clearPath();
        moveForward=moveStrafing=0;motionX=motionZ=0;
        rotationYaw=rotationYawHead=renderYawOffset=actionYaw();
    }
    private void finish(){
        endCast();
        dataManager.set(ACTION,0);
        locked=null;rest=recoveryTicks();
    }
    @Override public void onUpdate(){
        super.onUpdate();
        if(actionTick()>0)rotationYaw=rotationYawHead=renderYawOffset=actionYaw();
    }
    @Override public boolean canBePushed(){return actionTick()==0&&super.canBePushed();}
    @Override public void knockBack(Entity e,float power,double x,double z){
        if(actionTick()==0)super.knockBack(e,power,x,z);
    }
}
