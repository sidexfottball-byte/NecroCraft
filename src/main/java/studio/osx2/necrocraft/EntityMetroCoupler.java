package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.*;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

public final class EntityMetroCoupler extends EntityMob {
    public static final int WINDUP=24;
    static final float BRACE_DAMAGE=13;
    private static final DataParameter<Integer> MODE=EntityDataManager.createKey(EntityMetroCoupler.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> CLOCK=EntityDataManager.createKey(EntityMetroCoupler.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> FALL=EntityDataManager.createKey(EntityMetroCoupler.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> BASE=EntityDataManager.createKey(EntityMetroCoupler.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> LINE=EntityDataManager.createKey(EntityMetroCoupler.class,DataSerializers.VARINT);
    private boolean armed;
    private int rest=28;
    private EntityLivingBase locked;

    public EntityMetroCoupler(World w){super(w);setSize(.83F,1.78F);experienceValue=5;}
    @Override protected void entityInit(){
        super.entityInit();dataManager.register(MODE,0);dataManager.register(CLOCK,0);dataManager.register(FALL,0);
        dataManager.register(BASE,0);dataManager.register(LINE,0);
    }
    @Override protected void applyEntityAttributes(){
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(26);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.225);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24);
        setHealth(getMaxHealth());
    }
    public int mode(){return dataManager.get(MODE);}
    public int meter(){return dataManager.get(CLOCK);}
    public int chainFall(){return dataManager.get(FALL);}
    public int stationBase(){return dataManager.get(BASE);}
    public int chainZ(){return dataManager.get(LINE);}
    private void state(int a,int t){dataManager.set(MODE,a);dataManager.set(CLOCK,t);}
    boolean armed(){return armed;}
    boolean reaching(){return armed||mode()==1;}
    private void stop(){getNavigator().clearPath();moveForward=moveStrafing=0;motionX=motionZ=0;}
    void line(int base,int z){dataManager.set(BASE,base);dataManager.set(LINE,z);}
    @Override public boolean attackEntityAsMob(Entity any){return false;}

    void release(EntityLivingBase source,boolean fall){
        if(fall && armed)dataManager.set(FALL,20);
        state(0,0);locked=null;rest=30;
        DamageSource damage=source instanceof net.minecraft.entity.player.EntityPlayer
                ?DamageSource.causePlayerDamage((net.minecraft.entity.player.EntityPlayer)source).setDamageBypassesArmor()
                :DamageSource.causeMobDamage(source).setDamageBypassesArmor();
        // Props are separate hitboxes. Each legitimate brace pays its fixed damage even if both players hit together.
        hurtResistantTime=0;
        attackEntityFrom(damage,BRACE_DAMAGE);
    }

    @Override public void writeEntityToNBT(NBTTagCompound n){super.writeEntityToNBT(n);n.setBoolean("MetroArmed",armed);}
    @Override public void readEntityFromNBT(NBTTagCompound n){super.readEntityFromNBT(n);armed=n.getBoolean("MetroArmed");}

    @Override protected void updateAITasks(){
        super.updateAITasks();
        GateData.Gate gate=MetroEncounters.actorGate(this);
        if(gate==null)return;
        if(chainZ()==0)line(gate.id*GateRules.SPACING,MetroEncounters.chainZ(MetroEncounters.slot(this)));
        if(chainFall()>0)dataManager.set(FALL,chainFall()-1);
        boolean intact=MetroEncounters.braces(gate,MetroEncounters.slot(this))==0;
        int t=meter()+1;
        if(mode()==1){
            stop();
            getLookHelper().setLookPosition(stationBase()+14.5,66.8,chainZ()+.5,25,24);
            if(!intact){state(0,0);return;}
            if(t==WINDUP){
                armed=true;
                MetroProps.audioAt(world,getPosition(),MetroProps.RATTLE,.83F,.88F);
            }
            if(t>=38){state(0,0);rest=32;}else state(1,t);
            return;
        }
        if(mode()==2){
            stop();
            if(MetroEncounters.targetOkay(this,locked)){
                getLookHelper().setLookPositionWithEntity(locked,20,20);
                if(t==WINDUP && getDistanceSq(locked)<3.2 && canEntityBeSeen(locked)){
                    MetroProps.audioAt(world,getPosition(),MetroProps.CLICK,.65F,.73F);
                    locked.attackEntityFrom(DamageSource.causeMobDamage(this),2);
                }
            }
            if(t>=39){locked=null;state(0,0);rest=42;}else state(2,t);
            return;
        }
        if(rest>0)rest--;
        EntityLivingBase target=MetroEncounters.pick(this,gate,MetroEncounters.slot(this));
        if(!armed && intact){
            // The winch is anchored next to this car. Do not follow the party out of position before setting a line.
            stop();
            if(target!=null && rest<=0){state(1,1);MetroProps.audioAt(world,getPosition(),MetroProps.CRANK,.88F,.94F);}
            return;
        }
        if(target==null){getNavigator().clearPath();return;}
        getLookHelper().setLookPositionWithEntity(target,24,16);
        double d=getDistanceSq(target);
        if(d<3 && canEntityBeSeen(target)){
            stop();
            if(rest<=0&&MetroEncounters.canCouple(this,gate,target)){locked=target;state(2,1);}
        }else if(ticksExisted%8==0)getNavigator().tryMoveToEntityLiving(target,1);
    }
    boolean swiping(EntityLivingBase target){return mode()==2&&locked==target;}
}
