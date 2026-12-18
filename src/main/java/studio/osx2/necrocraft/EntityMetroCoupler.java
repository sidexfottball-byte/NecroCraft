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
    private int lastAtk=2;
    /** Mode 3, the chain whip: a line six paces long that drags whoever it catches towards the coupler. */
    static final int WHIP=18;
    /** Mode 4, the spool smash: both arms over the head, then the spool comes down in front of him. */
    static final int SMASH=20;
    private int rest=28;
    private boolean again;
    private static final DataParameter<Integer> ROLE=EntityDataManager.createKey(EntityMetroCoupler.class,DataSerializers.VARINT);
    /** 0 a coupler, 1 a switchman (a hook that drags the prey in from afar), 2 a foreman (big, spurs the others on). */
    public int role(){return dataManager.get(ROLE);}
    void setRole(int r,boolean heal){
        dataManager.set(ROLE,r);
        if(r==1)getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(22);
        else if(r==2){setSize(.95F,2.05F);getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(40);experienceValue=9;}
        if(heal)setHealth(getMaxHealth());
    }
    void hurry(){rest=Math.min(rest,3);}
    private float dmg(){return role()==2?3F:2F;}
    private void pull(EntityLivingBase e){
        double dx=posX-e.posX,dz=posZ-e.posZ,len=Math.max(.1,Math.hypot(dx,dz));
        e.attackEntityFrom(DamageSource.causeMobDamage(this),dmg());
        RoleSounds.play(this,RoleSounds.HOOK,1F,1F);
        e.motionX=dx/len*.85;e.motionZ=dz/len*.85;e.motionY=Math.max(e.motionY,.28);e.velocityChanged=true;
        e.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.SLOWNESS,30,1));
    }
    private void rally(){
        MetroProps.audioAt(world,getPosition(),MetroProps.RATTLE,.9F,.6F);
        RoleSounds.play(this,RoleSounds.FOREMAN,1F,1F);
        for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(12,4,12))){
            if(e==this||!e.isEntityAlive())continue;
            if(e instanceof EntityMetroClicker)((EntityMetroClicker)e).hurry();
            else if(e instanceof EntityMetroCoupler)((EntityMetroCoupler)e).hurry();
            else continue;
            e.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.RESISTANCE,80,0));
        }
    }
    /** The chain whips loose when its brace goes: whatever stands beside the line is struck, friend or foe of the gate. */
    private void lash(){
        net.minecraft.util.math.AxisAlignedBB a=new net.minecraft.util.math.AxisAlignedBB(stationBase()+13.8,66,chainZ()-.2,stationBase()+17.2,68.5,chainZ()+1.2);
        for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,a)){
            if(e==this||!e.isEntityAlive())continue;
            if(e instanceof EntityMetroClicker||e instanceof EntityMetroCoupler||MetroEncounters.targetOkay(this,e))
                e.attackEntityFrom(DamageSource.causeMobDamage(this),5F);
        }
    }
    @Override public void writeEntityToNBT(NBTTagCompound n){super.writeEntityToNBT(n);n.setBoolean("MetroArmed",armed);n.setInteger("MetroRole",role());}
    private boolean rage(){return getHealth()<getMaxHealth()*.5F;}
    private EntityLivingBase locked;

    public EntityMetroCoupler(World w){super(w);setSize(.83F,1.78F);experienceValue=5;}
    @Override protected void entityInit(){
        super.entityInit();dataManager.register(MODE,0);dataManager.register(CLOCK,0);dataManager.register(FALL,0);
        dataManager.register(BASE,0);dataManager.register(LINE,0);dataManager.register(ROLE,0);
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
    private final ClientClock clock=new ClientClock();
    public float visMeter(){return clock.value();}
    /** The sweep lands when the arm has swung round in front of the body. */
    static final int HIT=17;
    @Override public void onUpdate(){super.onUpdate();if(world.isRemote)clock.tick(mode(),meter());}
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
        if(fall && armed){dataManager.set(FALL,20);if(!world.isRemote)lash();}
        state(0,0);locked=null;rest=30;
        DamageSource damage=source instanceof net.minecraft.entity.player.EntityPlayer
                ?DamageSource.causePlayerDamage((net.minecraft.entity.player.EntityPlayer)source).setDamageBypassesArmor()
                :DamageSource.causeMobDamage(source).setDamageBypassesArmor();
        // Props are separate hitboxes. Each legitimate brace pays its fixed damage even if both players hit together.
        hurtResistantTime=0;
        attackEntityFrom(damage,BRACE_DAMAGE);
    }

    
    @Override public void readEntityFromNBT(NBTTagCompound n){super.readEntityFromNBT(n);armed=n.getBoolean("MetroArmed");if(n.getInteger("MetroRole")!=0)setRole(n.getInteger("MetroRole"),false);}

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
        if(mode()==3){
            stop();
            if(!MetroEncounters.targetOkay(this,locked)){state(0,0);rest=20;return;}
            if(t<=10)AttackAim.turn(this,locked,28F);
            if(t==WHIP){
                MetroProps.audioAt(world,getPosition(),MetroProps.SNAP,.9F,.9F);
                double a=Math.toRadians(renderYawOffset),dx=-Math.sin(a),dz=Math.cos(a);
                for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(8,1.8,8))){
                    if(e==this||!MetroEncounters.targetOkay(this,e))continue;
                    double rx=e.posX-posX,rz=e.posZ-posZ,fwd=rx*dx+rz*dz,side=Math.abs(rx*dz-rz*dx);
                    if(fwd<.6||fwd>7.8||side>1.05||Math.abs(e.posY-posY)>1.7||!canEntityBeSeen(e))continue;
                    e.attackEntityFrom(DamageSource.causeMobDamage(this),dmg()+1F);
                    e.motionX-=dx*.6;e.motionZ-=dz*.6;e.motionY=Math.max(e.motionY,.2);e.velocityChanged=true;
                }
            }
            if(t>=36){state(0,0);locked=null;rest=rage()?22:40;}else state(3,t);
            return;
        }
        if(mode()==4){
            stop();
            if(!MetroEncounters.targetOkay(this,locked)){state(0,0);rest=20;return;}
            if(t<SMASH-5)AttackAim.turn(this,locked,28F);
            if(t==SMASH){
                MetroProps.audioAt(world,getPosition(),MetroProps.CLICK,.9F,.55F);
                double a=Math.toRadians(renderYawOffset),cx=posX-Math.sin(a)*2.0,cz=posZ+Math.cos(a)*2.0;
                for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(4.5,1.2,4.5))){
                    if(e==this||!MetroEncounters.targetOkay(this,e)||Math.hypot(e.posX-cx,e.posZ-cz)>2.5||Math.abs(e.posY-posY)>1.6)continue;
                    double dx=e.posX-cx,dz=e.posZ-cz,len=Math.max(.1,Math.hypot(dx,dz));
                    e.attackEntityFrom(DamageSource.causeMobDamage(this),dmg()+2F);
                    e.motionX+=dx/len*.7;e.motionZ+=dz/len*.7;e.motionY=Math.max(e.motionY,.35);e.velocityChanged=true;
                }
            }
            if(t>=40){state(0,0);locked=null;rest=rage()?24:46;}else state(4,t);
            return;
        }
        if(mode()==2){
            stop();
            if(MetroEncounters.targetOkay(this,locked)){
                getLookHelper().setLookPositionWithEntity(locked,20,20);
                if(t<HIT-4)AttackAim.turn(this,locked,26F);
                if(t>=8 && t<HIT-1 && role()!=1 && getDistanceSq(locked)>2.4){
                    // the winch-hand lunges at the prey instead of waiting for it to come close
                    double dx=locked.posX-posX,dz=locked.posZ-posZ,len=Math.max(.1,Math.hypot(dx,dz));
                    move(net.minecraft.entity.MoverType.SELF,dx/len*.26,0,dz/len*.26);
                }
                if(t==HIT){
                    MetroProps.audioAt(world,getPosition(),MetroProps.CLICK,.65F,.73F);
                    if(role()==1 && getDistanceSq(locked)>4.4 && getDistanceSq(locked)<81 && canEntityBeSeen(locked))pull(locked);
                    // the blow is a sweep: anyone close beside the one it was aimed at is caught too
                    for(net.minecraft.entity.player.EntityPlayer p:world.getEntitiesWithinAABB(net.minecraft.entity.player.EntityPlayer.class,getEntityBoundingBox().grow(1.9,.8,1.9)))
                        if((p==locked||MetroEncounters.targetOkay(this,p)) && getDistanceSq(p)<4.4 && canEntityBeSeen(p) && AttackAim.inFront(this,p,100F))
                            p.attackEntityFrom(DamageSource.causeMobDamage(this),dmg());
                    if(!(locked instanceof net.minecraft.entity.player.EntityPlayer) && getDistanceSq(locked)<4.4 && canEntityBeSeen(locked))
                        locked.attackEntityFrom(DamageSource.causeMobDamage(this),dmg());
                }
            }
            if(t>=39){
                if(rage()&&!again&&MetroEncounters.targetOkay(this,locked)){again=true;state(2,1);}
                else{again=false;locked=null;state(0,0);rest=rage()?20:42;}
            }else state(2,t);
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
        if(role()==2&&ticksExisted%140==70)rally();
        boolean reach=d<40 && canEntityBeSeen(target);
        if(role()!=1 && reach && rest<=0 && MetroEncounters.canCouple(this,gate,target)){
            // the old swipe is joined by a whip at range and a smash up close, never the same blow three times running
            stop();
            if(AttackAim.turn(this,target,30F)<=12F){
                int pick=d<=4.8?(lastAtk==2?4:lastAtk==4?2:(rand.nextBoolean()?2:4)):3;
                if(d<=4.8&&rand.nextInt(100)<25)pick=3;
                lastAtk=pick;locked=target;state(pick,1);
                if(pick==3)MetroProps.audioAt(world,getPosition(),MetroProps.CRANK,.8F,1.1F);
            }
            return;
        }
        if(role()==1 && d>=9 && d<64 && canEntityBeSeen(target)){
            stop();
            if(rest<=0&&MetroEncounters.canCouple(this,gate,target)&&AttackAim.turn(this,target,30F)<=12F){locked=target;state(2,1);}
            return;
        }
        if(d<9 && canEntityBeSeen(target)){
            stop();
            if(rest<=0&&MetroEncounters.canCouple(this,gate,target)&&AttackAim.turn(this,target,30F)<=12F){locked=target;state(2,1);}
        }else if(ticksExisted%8==0)getNavigator().tryMoveToEntityLiving(target,1);
    }
    boolean swiping(EntityLivingBase target){return mode()==2&&locked==target;}
}
