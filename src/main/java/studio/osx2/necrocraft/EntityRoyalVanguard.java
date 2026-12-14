package studio.osx2.necrocraft;
import net.minecraft.world.*;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.*;
import net.minecraft.network.datasync.*;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import java.util.UUID;

@SummonableMob(id="royal_vanguard",mana=30,slots=1,level=1)
public final class EntityRoyalVanguard extends EntityMob {
 public static void register(Object mod){
  EntityRegistry.registerModEntity(new ResourceLocation("necrocraft","royal_vanguard"),EntityRoyalVanguard.class,"royal_vanguard",110,mod,80,2,true);
 }
 public static EntityRoyalVanguard create(World w){return new EntityRoyalVanguard(w);}
 static EntityLiving slot(World w,int rank,GateData.Gate gate,boolean boss){
  if(!boss&&rank==5&&gate.royal()&&!gate.private_()&&gate.stage==1)return create(w);
  return GateDungeon.minion(w,rank);
 }
 static void arrival(WorldServer w,EnumParticleTypes type,double x,double y,double z,int count,double a,double b,double c,double d,int[] args,EntityLiving mob){
  if(!(mob instanceof EntityRoyalVanguard))w.spawnParticle(type,x,y,z,count,a,b,c,d,args);
 }
 private static final DataParameter<Integer> TIME=EntityDataManager.createKey(EntityRoyalVanguard.class,DataSerializers.VARINT);
 private static final DataParameter<Float> YAW=EntityDataManager.createKey(EntityRoyalVanguard.class,DataSerializers.FLOAT);
 private static final DataParameter<Boolean> RIPOSTE=EntityDataManager.createKey(EntityRoyalVanguard.class,DataSerializers.BOOLEAN);
 public static final int IMPACT=21, END=40;
 private int waitTicks;
 private EntityLivingBase locked;
 public EntityRoyalVanguard(World w){
  super(w);setSize(.65f,1.66f);experienceValue=6;waitTicks=rand.nextInt(8);
 }
 protected void entityInit(){
  super.entityInit();dataManager.register(TIME,0);dataManager.register(YAW,0f);dataManager.register(RIPOSTE,false);
 }
 protected void applyEntityAttributes(){
  super.applyEntityAttributes();
  getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16*2.75);
  getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.287);
  getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3*1.75);
  getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(5);
  getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(16*3);
  getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.28);
 }
 protected void initEntityAI(){
  tasks.addTask(0,new EntityAISwimming(this));
  targetTasks.addTask(1,new EntityAINearestAttackableTarget<EntityPlayer>(this,EntityPlayer.class,true));
 }
 public int age(){return dataManager.get(TIME);}
 public float facing(){return dataManager.get(YAW);}
 public boolean riposte(){return dataManager.get(RIPOSTE);}
 public boolean guarding(){return age()>=4&&age()<=14;}
 private UUID owner(){
  UUID u=Servants.ownerOf(this);
  if(u==null&&getEntityData().hasUniqueId("necrocraft.owner"))u=getEntityData().getUniqueId("necrocraft.owner");
  return u;
 }
 private boolean eligible(EntityLivingBase p){
  if(p==null||p==this||!p.isEntityAlive()||p.world!=world||isOnSameTeam(p))return false;
  UUID id=owner();
  if(id!=null)return !(p instanceof EntityPlayer)&&!id.equals(p.getUniqueID())&&!id.equals(Servants.ownerOf(p))&&ServantAi.isAttackable(p);
  if(p instanceof EntityPlayer)return !((EntityPlayer)p).isSpectator()&&!((EntityPlayer)p).isCreative();
  return Servants.ownerOf(p)!=null||p==getAttackTarget()&&!(p instanceof EntityRoyalVanguard);
 }
 private boolean inFront(EntityLivingBase p,double limit){
  double r=Math.toRadians(facing()),x=p.posX-posX,z=p.posZ-posZ;
  return z*Math.cos(r)-x*Math.sin(r)>limit*Math.sqrt(x*x+z*z);
 }
 public boolean attackEntityFrom(DamageSource src,float amount){
  Entity attack=src.getTrueSource();
  if(!world.isRemote&&guarding()&&attack instanceof EntityLivingBase&&eligible((EntityLivingBase)attack)&&
    !src.isDamageAbsolute()&&!src.isUnblockable()&&inFront((EntityLivingBase)attack,.56)&&canEntityBeSeen(attack)&&amount>0){
   locked=(EntityLivingBase)attack;dataManager.set(RIPOSTE,true);dataManager.set(TIME,15);
   return false;
  }
  return super.attackEntityFrom(src,amount);
 }
 private void cut(){
  EntityLivingBase p=locked;
  if(!eligible(p)||getDistanceSq(p)>2.7*2.7||Math.abs(p.posY-posY)>1.55||!canEntityBeSeen(p)||!inFront(p,.69))return;
  p.attackEntityFrom(DamageSource.causeMobDamage(this),(float)getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
 }
 protected void updateAITasks(){
  int t=age();
  if(t>0){
   if(owner()!=null&&getAttackTarget()!=locked){resetPose();return;}
   getNavigator().clearPath();
   if(++t==IMPACT)cut();
   if(t>END){resetPose();return;}
   dataManager.set(TIME,t);return;
  }
  if(waitTicks>0)waitTicks--;
  EntityLivingBase p=getAttackTarget();
  if(!eligible(p)){if(p!=null)setAttackTarget(null);return;}
  getLookHelper().setLookPositionWithEntity(p,30f,25f);
  if(getDistanceSq(p)>2.25*2.25||!canEntityBeSeen(p)||Math.abs(p.posY-posY)>1.55){
   if(ticksExisted%5==0)getNavigator().tryMoveToEntityLiving(p,1.05);return;
  }
  getNavigator().clearPath();
  if(waitTicks==0){
   locked=p;
   dataManager.set(YAW,(float)Math.toDegrees(Math.atan2(posX-p.posX,p.posZ-posZ)));
   dataManager.set(RIPOSTE,false);dataManager.set(TIME,1);
  }
 }
 private void resetPose(){locked=null;waitTicks=8+rand.nextInt(6);dataManager.set(TIME,0);dataManager.set(RIPOSTE,false);}
 public void onUpdate(){
  super.onUpdate();
  if(age()>0)renderYawOffset=rotationYawHead=rotationYaw=facing();
 }
}
