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
    private long lureUntil;
    private int rest=27, lane;
    private EntityLivingBase locked;

    public EntityMetroClicker(World w){super(w);setSize(.85F,.72F);experienceValue=3;}
    @Override protected void entityInit(){super.entityInit();dataManager.register(MODE,0);dataManager.register(CLOCK,0);}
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
    int lane(){return lane;}
    private void state(int mode,int t){dataManager.set(MODE,mode);dataManager.set(CLOCK,t);}
    private void stop(){
        getNavigator().clearPath();
        moveForward=moveStrafing=0;motionX=motionZ=0;
    }
    private void idle(){locked=null;lane=0;state(0,0);rest=38;}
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
                if(t==WINDUP){
                    MetroProps.audioAt(world,getPosition(),MetroProps.CLICK,.64F,.85F);
                    if(lane==0){
                        if(getDistanceSq(locked)<2.65&&canEntityBeSeen(locked))
                            locked.attackEntityFrom(DamageSource.causeMobDamage(this),2);
                    }else MetroEncounters.snapLane(this,gate.id,lane);
                }
                if(t>=WINDUP+13)idle(); else state(1,t);
                return;
            default: break;
        }
        EntityLivingBase target=MetroEncounters.pick(this,gate,0);
        if(rest>0)rest--;
        if(target==null){getNavigator().clearPath();return;}
        getLookHelper().setLookPositionWithEntity(target,24,16);
        int l=MetroEncounters.laneNear(target,gate.id);
        int targetLane=l!=0 && Math.abs(posZ-10.5)<3.0 && Math.abs(posX-(stationBase()+l*2.65))<3.0?l:0;
        boolean close=getDistanceSq(target)<2.2 && canEntityBeSeen(target);
        if(rest<=0 && (close||targetLane!=0) && MetroEncounters.canClick(this,gate,target)){
            locked=target;lane=targetLane;stop();
            state(1,1);MetroProps.audioAt(world,getPosition(),MetroProps.RATTLE,.56F,1.26F);
        }else if(ticksExisted%6==0 && (getDistanceSq(target)>1.65 || !canEntityBeSeen(target))){
            getNavigator().tryMoveToEntityLiving(target,1);
        }else if(close){stop();}
    }

    private int stationBase(){return getEntityData().getInteger(GateDungeon.TAG)*GateRules.SPACING;}
}
