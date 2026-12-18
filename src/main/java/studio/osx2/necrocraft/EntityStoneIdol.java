package studio.osx2.necrocraft;

import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.datasync.*;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.*;
import net.minecraft.world.World;

@SummonableMob(id="stone_idol",mana=30,slots=1,level=1)
public final class EntityStoneIdol extends EntityMob {
    public static final int IMPACT=24, WAVE=16, END=64;
    public static final double REACH=4.8;
    private static final DataParameter<Integer> CLOCK=EntityDataManager.createKey(EntityStoneIdol.class,DataSerializers.VARINT);
    private final Set<UUID> crossed=new HashSet<>();
    private int rest=12;
    private boolean combo, comboUsed;
    private boolean rage(){return getHealth()<getMaxHealth()*.5F;}
    private boolean wild(){return Servants.ownerOf(this)==null&&!getEntityData().hasUniqueId("necrocraft.owner");}
    /** Splinters of the floor jump up behind the wave: whoever hops the crest and lands on them is hit a moment later. */
    private void shards(){
        if(!wild())return;
        int n=rage()?6:4;
        double start=rand.nextDouble()*Math.PI*2;
        for(int ring=0;ring<2;ring++)for(int i=0;i<n;i++){
            double a=start+i*Math.PI*2/n+ring*Math.PI/n, r=ring==0?3.2:6.0;
            EntityMercFx.root(this,cx+Math.sin(a)*r,cy,cz+Math.cos(a)*r,3F,6+ring*5+i%3);
        }
    }
    private double cx,cy,cz;
    public EntityStoneIdol(World w){super(w);setSize(.94f,1.96f);experienceValue=5;}
    public static EntityStoneIdol create(World w){return new EntityStoneIdol(w);}
    protected void entityInit(){super.entityInit();dataManager.register(CLOCK,0);dataManager.register(MOVE,0);dataManager.register(DIR,0f);dataManager.register(RISE,0f);dataManager.register(STOP,false);dataManager.register(ROLE,0);}
    private static final DataParameter<Integer> ROLE=EntityDataManager.createKey(EntityStoneIdol.class,DataSerializers.VARINT);
    /** 0 a plain idol, 1 a guardian (big, slow, covers the others), 2 a thrower (keeps away, hurls rubble). */
    public int role(){return dataManager.get(ROLE);}
    void setRole(int r,boolean heal){
        dataManager.set(ROLE,r);
        if(r==1){
            setSize(1.15F,2.35F);
            getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(44);
            getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.19);
            getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4);
            getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.7);
            experienceValue=10;
        }else if(r==2){
            setSize(.85F,1.8F);
            getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16);
            getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.24);
            experienceValue=7;
        }
        if(heal)setHealth(getMaxHealth());
    }
    @Override public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound n){super.writeEntityToNBT(n);n.setInteger("IdolRole",role());}
    @Override public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound n){super.readEntityFromNBT(n);if(n.getInteger("IdolRole")!=0)setRole(n.getInteger("IdolRole"),false);}
    /** The guardian stands in front: every gate monster close to him is shielded. */
    private void cover(){
        if(ticksExisted%100==0)RoleSounds.play(this,RoleSounds.GUARD,.9F,1F);
        for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(8,3,8))){
            if(e==this||!e.isEntityAlive())continue;
            if(e instanceof EntityMetroClicker||e instanceof EntityMetroCoupler||e instanceof EntityStoneIdol)
                e.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.RESISTANCE,50,0,false,true));
        }
    }
    private void retreat(EntityLivingBase t){
        double dx=posX-t.posX,dz=posZ-t.posZ,len=Math.max(.1,Math.hypot(dx,dz));
        getNavigator().tryMoveToXYZ(posX+dx/len*4,posY,posZ+dz/len*4,1.1);
    }
    public int age(){return dataManager.get(CLOCK);}
    private final ClientClock clock=new ClientClock();
    /** The attack time as the client draws it: smooth, never stalling on a late packet. */
    public float visAge(){return clock.value();}
    protected void applyEntityAttributes(){
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.226);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
    }
    protected void initEntityAI(){
        tasks.addTask(0,new EntityAISwimming(this));
        targetTasks.addTask(1,new EntityAINearestAttackableTarget<EntityPlayer>(this,EntityPlayer.class,true));
    }
    public boolean attackEntityAsMob(Entity victim){return false;}
    private boolean enemy(EntityLivingBase e){
        if(e==null||e==this||!e.isEntityAlive()||e.world!=world||isOnSameTeam(e))return false;
        UUID owner=Servants.ownerOf(this);
        if(owner==null&&getEntityData().hasUniqueId("necrocraft.owner"))owner=getEntityData().getUniqueId("necrocraft.owner");
        if(owner!=null)return !(e instanceof EntityPlayer)&&!owner.equals(e.getUniqueID())
            &&!owner.equals(Servants.ownerOf(e))&&ServantAi.isAttackable(e);
        if(e instanceof EntityPlayer)return !((EntityPlayer)e).isSpectator()&&!((EntityPlayer)e).isCreative();
        return Servants.ownerOf(e)!=null || e==locked && DungeonRetaliation.legal(this,e)
            || e==getAttackTarget()&&!(e instanceof EntityStoneIdol);
    }
    private void wave(int tick){
        double r=REACH*tick/WAVE;
        for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,
                new AxisAlignedBB(cx-r,cy-.5,cz-r,cx+r,cy+2.5,cz+r))){
            if(!enemy(e)||Math.hypot(e.posX-cx,e.posZ-cz)>r||!crossed.add(e.getUniqueID()))continue;
            // Each footpoint is swept once: landing behind the crest is safe.
            if(e.posY-cy<=.32&&e.posY-cy>=-.45&&canEntityBeSeen(e))
                e.attackEntityFrom(DamageSource.causeMobDamage(this),(float)getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
        }
    }
    private static final DataParameter<Integer> MOVE=EntityDataManager.createKey(EntityStoneIdol.class,DataSerializers.VARINT);
    private static final DataParameter<Float> DIR=EntityDataManager.createKey(EntityStoneIdol.class,DataSerializers.FLOAT);
    private static final DataParameter<Float> RISE=EntityDataManager.createKey(EntityStoneIdol.class,DataSerializers.FLOAT);
    private static final DataParameter<Boolean> STOP=EntityDataManager.createKey(EntityStoneIdol.class,DataSerializers.BOOLEAN);
    public int moveKind(){return dataManager.get(MOVE);}
    public float direction(){return dataManager.get(DIR);}
    public float rise(){return dataManager.get(RISE);}
    public boolean stopped(){return dataManager.get(STOP);}
    private EntityLivingBase locked;
    private int last=-1,priority;
    private long blockedUntil;
    private boolean partner(EntityStoneIdol other){
        return other!=this&&other.isEntityAlive()&&Objects.equals(Servants.ownerOf(this),Servants.ownerOf(other))
            &&getEntityData().getInteger(GateDungeon.TAG)==other.getEntityData().getInteger(GateDungeon.TAG)
            &&(getEntityData().hasKey(GateDungeon.TAG)||getAttackTarget()==other.getAttackTarget());
    }
    private List<EntityStoneIdol> nearby(){
        return world.getEntitiesWithinAABB(EntityStoneIdol.class,getEntityBoundingBox().grow(60,12,60));
    }
    private boolean myTurn(){
        if(world.getTotalWorldTime()<blockedUntil)return false;
        for(EntityStoneIdol other:nearby())if(partner(other)&&(other.age()!=0||other.priority>priority&&other.rest<=0
                &&other.enemy(other.getAttackTarget())&&other.canEntityBeSeen(other.getAttackTarget())
                &&other.getDistanceSq(other.getAttackTarget())<144&&other.onGround))return false;
        return true;
    }
    private void aim(EntityLivingBase target){
        double x=target.posX-posX,z=target.posZ-posZ;
        dataManager.set(DIR,(float)Math.toDegrees(Math.atan2(-x,z)));
        dataManager.set(RISE,(float)MathHelper.clamp((target.posY+target.height*.55-posY-1)/Math.max(1,Math.hypot(x,z)),-.5,.5));
    }
    private double ux(){return -Math.sin(Math.toRadians(direction()));}
    private double uz(){return Math.cos(Math.toRadians(direction()));}
    private void hurt(EntityLivingBase e){
        if(enemy(e)&&crossed.add(e.getUniqueID())&&canEntityBeSeen(e))
            e.attackEntityFrom(DamageSource.causeMobDamage(this),(float)getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
    }
    private void clap(){
        double x=locked.posX-posX,z=locked.posZ-posZ;
        double f=x*ux()+z*uz();
        if(f>=0&&f<=2.55&&Math.abs(z*ux()-x*uz())<.88&&Math.abs(locked.posY-posY)<1.25)hurt(locked);
    }
    private Vec3d path(double d){return new Vec3d(cx+ux()*d,cy+1+rise()*d,cz+uz()*d);}
    private void bolt(int step){
        Vec3d a=path(.65+(step-1)*.65),b=path(.65+step*.65);
        if(world.rayTraceBlocks(a,b,false,true,false)!=null){dataManager.set(STOP,true);return;}
        AxisAlignedBB box=locked.getEntityBoundingBox().grow(.22);
        if(box.contains(a)||box.calculateIntercept(a,b)!=null){hurt(locked);dataManager.set(STOP,true);}
    }
    private void charge(){
        double x=posX,z=posZ,dx=ux()*5/9,dz=uz()*5/9;
        if(!onGround||world.getCollisionBoxes(this,getEntityBoundingBox().offset(dx,-.22,dz)).isEmpty()
            ||!world.getCollisionBoxes(this,getEntityBoundingBox().offset(dx,0,dz)).isEmpty()){
            dataManager.set(STOP,true);return;
        }
        move(MoverType.SELF,dx,0,dz);
        if(Math.hypot(posX-x,posZ-z)<.50)dataManager.set(STOP,true);
        if(getEntityBoundingBox().grow(.28,.03,.28).intersects(locked.getEntityBoundingBox()))hurt(locked);
    }
    private void finish(){
        if(isEntityAlive())for(EntityStoneIdol o:nearby())if(partner(o)){
            o.blockedUntil=world.getTotalWorldTime()+40;o.priority++;
        }
        int ended=moveKind();
        // wounded, the idol does not wait: the same blow comes twice
        boolean again=rage()&&!comboUsed&&isEntityAlive()&&(ended==0||ended==1||ended==3||role()==2&&ended==2);
        comboUsed=again;combo=again;
        rest=again?5:rage()?20:41;priority=0;locked=null;dataManager.set(CLOCK,0);dataManager.set(MOVE,0);
    }
    @Override protected void updateAITasks(){
        super.updateAITasks();
        EntityLivingBase target=getAttackTarget();
        int t=age();
        if(t==0){
            target=DungeonRetaliation.prefer(this,target,p0->true);
            if(target!=getAttackTarget())setAttackTarget(target);
            if(rest>0)rest--;
            if(!enemy(target))return;
            getLookHelper().setLookPositionWithEntity(target,25,20);
            double d=getDistanceSq(target);
            if(role()==1&&ticksExisted%20==0)cover();
            if(role()==2&&d<20&&rest>0&&ticksExisted%6==0)retreat(target);
            if(d>144||!onGround||!canEntityBeSeen(target)||rest>0||role()==1&&d>23){
                if(d>(role()==2?64:12.25)&&ticksExisted%6==0)getNavigator().tryMoveToEntityLiving(target,1);
                return;
            }
            if(!myTurn())return;
            // turn on the spot to the prey first, a step at a time: the move itself pins the body to its aim and must not snap it
            float off=MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-(target.posX-posX),target.posZ-posZ))-renderYawOffset);
            if(Math.abs(off)>6){
                getNavigator().clearPath();
                rotationYaw=renderYawOffset=rotationYawHead=renderYawOffset+MathHelper.clamp(off,-22f,22f);
                return;
            }
            int k=d<=5.76?(last==1?0:1):d<=12.25?0:d<=36?3:2;
            if(role()==1)k=d<=5.76?(last==1?0:1):0;
            else if(role()==2)k=d<=5.76&&rand.nextInt(3)>0?(last==1?0:1):2;
            if(combo){if(last==0||last==3||last==1&&d<=5.76||last==2&&role()==2)k=last;combo=false;}
            last=k;locked=target;aim(target);crossed.clear();cx=posX;cy=posY;cz=posZ;
            dataManager.set(MOVE,k);dataManager.set(STOP,false);
        }
        int k=moveKind();
        if(!enemy(locked)||Servants.ownerOf(this)!=null&&target!=locked){finish();return;}
        getNavigator().clearPath();moveForward=moveStrafing=0;motionX=motionZ=0;
        ++t;
        if(k==2&&t<=13)aim(locked);
        if(k==2&&t==20&&role()==2&&wild()&&locked!=null){EntityMercFx.root(this,locked.posX,locked.posY,locked.posZ,4F,4);RoleSounds.play(this,RoleSounds.THROW,1F,1F);} // a lump of rubble drops where the prey stands
        if(k==0){
            if(t==IMPACT){cx=posX;cy=posY;cz=posZ;shards();}
            if(t>IMPACT&&t<=IMPACT+WAVE)wave(t-IMPACT);
        }else if(k==1&&t==18)clap();
        else if(k==2&&t>20&&t<=40&&!stopped())bolt(t-20);
        else if(k==3&&t>18&&t<=27&&!stopped())charge();
        if(t>=(k==0?END:k==1?38:k==2?44:55)){finish();return;}
        dataManager.set(CLOCK,t);
    }
    @Override public void onUpdate(){
        super.onUpdate();
        if(world.isRemote)clock.tick(moveKind(),age());
        if(age()>0){
            // the body follows the aim a few degrees a tick instead of snapping to it
            float cur=renderYawOffset,off=MathHelper.wrapDegrees(direction()-cur);
            renderYawOffset=rotationYawHead=rotationYaw=cur+MathHelper.clamp(off,-30f,30f);
        }
    }
    @Override public boolean canBePushed(){return age()==0&&super.canBePushed();}
    @Override public void knockBack(Entity e,float power,double x,double z){
        if(age()==0||age()>IMPACT+WAVE)super.knockBack(e,power,x,z);
    }
}

