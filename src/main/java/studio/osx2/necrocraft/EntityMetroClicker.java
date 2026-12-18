package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.network.datasync.*;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class EntityMetroClicker extends EntityMob {
    public static final int WINDUP=24;
    private static final DataParameter<Integer> MODE=EntityDataManager.createKey(EntityMetroClicker.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> CLOCK=EntityDataManager.createKey(EntityMetroClicker.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> ROLE=EntityDataManager.createKey(EntityMetroClicker.class,DataSerializers.VARINT);
    private long lureUntil;
    private int rest=27, lane, hop;
    private long leapAfter, burstAfter;
    private double lx, lz;
    private final java.util.Set<java.util.UUID> struck=new java.util.HashSet<>();
    /** Mode 4, a leaping bite: crouch, spring along a line fixed beforehand, bite whoever it meets, land and stumble. */
    static final int LEAP=16;
    /** Mode 5, a rattle burst: the legs shake, then slam the floor and throw everything near away. */
    static final int BURST=17;
    private void strike(float damage,double push){
        for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(.45,.3,.45))){
            if(e==this||!MetroEncounters.targetOkay(this,e)||!struck.add(e.getUniqueID()))continue;
            e.attackEntityFrom(DamageSource.causeMobDamage(this),damage);
            e.motionX+=lx*push;e.motionZ+=lz*push;e.motionY=Math.max(e.motionY,.22);e.velocityChanged=true;
        }
    }
    private boolean combo, landed;
    private EntityLivingBase locked;

    public EntityMetroClicker(World w){super(w);setSize(.85F,.72F);experienceValue=3;}
    @Override protected void entityInit(){super.entityInit();dataManager.register(MODE,0);dataManager.register(CLOCK,0);dataManager.register(ROLE,0);}
    /** 0 a snapper, 1 a runner (small, quick, brittle), 2 an elder (big, hits hard, spurs the others on). */
    public int role(){return dataManager.get(ROLE);}
    void setRole(int r,boolean heal){
        dataManager.set(ROLE,r);
        if(r==1){setSize(.7F,.6F);getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(9);getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.36);}
        else if(r==2){setSize(1.1F,.95F);getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30);getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.25);experienceValue=8;}
        if(heal)setHealth(getMaxHealth());
    }
    void hurry(){rest=Math.min(rest,3);}
    private void rally(){
        MetroProps.audioAt(world,getPosition(),MetroProps.RATTLE,.9F,.7F);
        RoleSounds.play(this,RoleSounds.ELDER,1F,1F);
        for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(12,4,12))){
            if(e==this||!e.isEntityAlive())continue;
            if(e instanceof EntityMetroClicker)((EntityMetroClicker)e).hurry();
            else if(e instanceof EntityMetroCoupler)((EntityMetroCoupler)e).hurry();
            else continue;
            e.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.SPEED,80,0));
        }
    }
    @Override public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound n){super.writeEntityToNBT(n);n.setInteger("MetroRole",role());}
    @Override public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound n){super.readEntityFromNBT(n);if(n.getInteger("MetroRole")!=0)setRole(n.getInteger("MetroRole"),false);}
    @Override protected void applyEntityAttributes(){
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(14);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.27);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
        setHealth(getMaxHealth());
    }
    public int mode(){return dataManager.get(MODE);}
    public int meter(){return dataManager.get(CLOCK);}
    private final ClientClock clock=new ClientClock();
    public float visMeter(){return clock.value();}
    /** The bite lands as the jaws snap shut. */
    static final int HIT=26;
    @Override public void onUpdate(){super.onUpdate();if(world.isRemote)clock.tick(mode(),meter());}
    int lane(){return lane;}
    private void state(int mode,int t){dataManager.set(MODE,mode);dataManager.set(CLOCK,t);}
    private void stop(){
        getNavigator().clearPath();
        moveForward=moveStrafing=0;motionX=motionZ=0;
    }
    private void idle(){locked=null;lane=0;state(0,0);rest=combo?7:role()==1?24:38;combo=false;}
    /** Close by, it does not stand still: it slips round the prey to one side, as the hounds do. */
    private void circle(EntityLivingBase t){
        double a=Math.atan2(posZ-t.posZ,posX-t.posX)+((getEntityId()&1)==0?.9:-.9);
        getNavigator().tryMoveToXYZ(t.posX+Math.cos(a)*2.3,t.posY,t.posZ+Math.sin(a)*2.3,1.18);
    }
    void lure(long until){
        idle();lureUntil=until;
        getNavigator().clearPath();
        state(2,1);
    }
    void capture(){
        stop();
        lureUntil=0;locked=null;lane=0;
        state(3,1);
    }
    @Override public boolean attackEntityAsMob(Entity entity){return false;}
    @Override public boolean attackEntityFrom(DamageSource source,float amount){
        return mode()!=3&&super.attackEntityFrom(source,amount);
    }
    @Override public boolean canBePushed(){return mode()!=3 && super.canBePushed();}

    @Override protected void updateAITasks(){
        super.updateAITasks();
        GateData.Gate gate=MetroEncounters.actorGate(this);
        if(gate==null)return;
        long now=world.getTotalWorldTime();
        int t=meter()+1;
        switch(mode()){
            case 3:
                stop();if(t>=22)setDead();else state(3,t);return;
            case 2:
                if(now>=lureUntil){idle();return;}
                BlockPos goal=MetroEncounters.cage(gate.id);
                if(MetroEncounters.inCage(this,gate.id))stop();
                else if(t%6==1||getNavigator().noPath())
                    getNavigator().tryMoveToXYZ(goal.getX()+.5,65,4.0,1.22);
                state(2,t);return;
            case 1:
                if(!MetroEncounters.targetOkay(this,locked)){idle();return;}
                stop();
                double x=stationBase()+lane*2.7+.5;
                getLookHelper().setLookPosition(lane==0?locked.posX:x,locked.posY+.45,lane==0?locked.posZ:10.5,32,28);
                if(lane==0&&t<HIT-5)AttackAim.turn(this,locked,26F);
                if(t==HIT){
                    MetroProps.audioAt(world,getPosition(),MetroProps.CLICK,.64F,.85F);
                    if(lane==0){
                        if(getDistanceSq(locked)<2.65&&canEntityBeSeen(locked)&&AttackAim.inFront(this,locked,75F))
                            landed=locked.attackEntityFrom(DamageSource.causeMobDamage(this),role()==2?4:2);
                    }else MetroEncounters.snapLane(this,gate.id,lane);
                }
                if(t>=WINDUP+13){combo=landed&&lane==0&&rand.nextInt(100)<(role()==1?65:45);landed=false;idle();} else state(1,t);
                return;
            case 4:
                if(!MetroEncounters.targetOkay(this,locked)){idle();return;}
                if(t<LEAP-1){stop();AttackAim.turn(this,locked,28F);}
                if(t==LEAP-1){
                    double a=Math.toRadians(renderYawOffset);lx=-Math.sin(a);lz=Math.cos(a);struck.clear();
                    MetroProps.audioAt(world,getPosition(),MetroProps.RATTLE,.7F,1.3F);
                }
                if(t>=LEAP&&t<LEAP+9){
                    motionX=lx*.72;motionZ=lz*.72;
                    if(t==LEAP){motionY=.36;velocityChanged=true;}
                    strike(role()==2?5F:3F,.5);
                    if(collidedHorizontally&&t>LEAP+2){state(4,LEAP+9);return;}
                } else if(t>=LEAP+9)stop();
                if(t>=LEAP+22){idle();rest=Math.max(rest,role()==1?20:30);}else state(4,t);
                return;
            case 5:
                stop();
                if(t==BURST){
                    MetroProps.audioAt(world,getPosition(),MetroProps.SNAP,.9F,.8F);
                    for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(3.1,.8,3.1))){
                        if(e==this||!MetroEncounters.targetOkay(this,e)||Math.hypot(e.posX-posX,e.posZ-posZ)>3.2)continue;
                        double dx=e.posX-posX,dz=e.posZ-posZ,len=Math.max(.1,Math.hypot(dx,dz));
                        e.attackEntityFrom(DamageSource.causeMobDamage(this),role()==2?4F:3F);
                        e.motionX+=dx/len*.8;e.motionZ+=dz/len*.8;e.motionY=Math.max(e.motionY,.3);e.velocityChanged=true;
                    }
                }
                if(t>=BURST+14){idle();rest=Math.max(rest,34);}else state(5,t);
                return;
            default: break;
        }
        EntityLivingBase target=MetroEncounters.pick(this,gate,0);
        if(rest>0)rest--;
        if(hop>0)hop--;
        if(target==null){getNavigator().clearPath();return;}
        if(role()==2&&ticksExisted%110==55)rally();
        getLookHelper().setLookPositionWithEntity(target,24,16);
        int l=MetroEncounters.laneNear(target,gate.id);
        int targetLane=l!=0 && Math.abs(posZ-10.5)<3.0 && Math.abs(posX-(stationBase()+l*2.65))<3.0?l:0;
        boolean close=getDistanceSq(target)<2.2 && canEntityBeSeen(target);
        double far=getDistanceSq(target);
        if(rest<=0 && onGround && targetLane==0 && canEntityBeSeen(target) && MetroEncounters.canClick(this,gate,target)){
            if(far>=6 && far<42 && now>=leapAfter && AttackAim.turn(this,target,30F)<=10F){
                // the leap replaces the old toothless hop: it commits, it bites, and it leaves the clicker open afterwards
                locked=target;stop();
                leapAfter=now+(role()==1?45:80)+rand.nextInt(40);
                if(role()==1)RoleSounds.play(this,RoleSounds.RUNNER,.8F,1F+rand.nextFloat()*.2F);
                state(4,1);return;
            }
            if(far<5.5 && now>=burstAfter && rand.nextInt(100)<35){
                locked=target;stop();
                burstAfter=now+170;
                MetroProps.audioAt(world,getPosition(),MetroProps.RATTLE,.9F,.6F);
                state(5,1);return;
            }
        }
        if(rest<=0 && (close||targetLane!=0) && MetroEncounters.canClick(this,gate,target)
                && (targetLane!=0 || AttackAim.turn(this,target,30F)<=12F)){
            locked=target;lane=targetLane;stop();
            state(1,1);MetroProps.audioAt(world,getPosition(),MetroProps.RATTLE,.56F,1.26F);
        }else if(rest>0 && far>2.6 && far<30 && canEntityBeSeen(target)){
            if(ticksExisted%8==0)circle(target);
        }else if(ticksExisted%6==0 && (getDistanceSq(target)>1.65 || !canEntityBeSeen(target))){
            getNavigator().tryMoveToEntityLiving(target,1);
        }else if(close){stop();}
    }

    private int stationBase(){return getEntityData().getInteger(GateDungeon.TAG)*GateRules.SPACING;}
}
