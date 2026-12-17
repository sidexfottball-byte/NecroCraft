package studio.osx2.necrocraft;
import net.minecraft.world.*;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.network.datasync.*;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import java.util.UUID;

@SummonableMob(id="royal_halberd",mana=45,slots=1,level=1)
public final class EntityRoyalHalberd extends EntityMob {
 public static void register(Object mod){
  EntityRegistry.registerModEntity(new ResourceLocation("necrocraft","royal_halberd"),EntityRoyalHalberd.class,"royal_halberd",111,mod,80,2,true);
 }
 public static EntityRoyalHalberd create(World w){return new EntityRoyalHalberd(w);}
 static EntityLiving slot(World w,int rank,GateData.Gate gate,boolean boss){
  if(!boss&&rank==5&&gate.royal()&&!gate.private_()&&gate.stage==2)return create(w);
  return EntityRoyalVanguard.slot(w,rank,gate,boss);
 }
 static void arrival(WorldServer w,EnumParticleTypes type,double x,double y,double z,int count,double a,double b,double c,double d,int[] args,EntityLiving mob){
  if(!(mob instanceof EntityRoyalHalberd))EntityRoyalVanguard.arrival(w,type,x,y,z,count,a,b,c,d,args,mob);
 }
 private static final DataParameter<Integer> TIME=EntityDataManager.createKey(EntityRoyalHalberd.class,DataSerializers.VARINT);
 private static final DataParameter<Float> YAW=EntityDataManager.createKey(EntityRoyalHalberd.class,DataSerializers.FLOAT);
 public static final int IMPACT=11, OPEN_END=IMPACT+22, END=OPEN_END+11;
 public static final double INNER=1.45,OUTER=3.65,HALF_ARC=Math.toRadians(75);
 private EntityLivingBase committed;
 private int waitTicks=-1,retreatTicks=0;
 public EntityRoyalHalberd(World w){super(w);setSize(.94f,2.52f);experienceValue=10;}
 protected void entityInit(){
  super.entityInit();dataManager.register(TIME,0);dataManager.register(STYLE,0);dataManager.register(YAW,0f);
 }
 protected void applyEntityAttributes(){
  super.applyEntityAttributes();
  getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(66);
  getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.30);
  getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(10);
  getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(6);
  getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48);
  getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.82);
 }
 protected void initEntityAI(){
  tasks.addTask(0,new EntityAISwimming(this));
  targetTasks.addTask(1,new EntityAINearestAttackableTarget<EntityPlayer>(this,EntityPlayer.class,true));
 }
 private static final DataParameter<Integer> STYLE=EntityDataManager.createKey(EntityRoyalHalberd.class,DataSerializers.VARINT);
 private int turn;
 public int style(){return age()>0?dataManager.get(STYLE):0;}
 public int age(){return dataManager.get(TIME);}
 // Interpolate a single clock for both the rig and the trail. Packet gaps must
 // not restart a frame, or rewind the swing on receipt of a late update.
 private float lastPose, pose;
 private int lastPacketAge;
 private void advancePose(){
  int target=age();
  lastPose=pose;
  if(target<=0){lastPose=pose=0;}
  else if(lastPacketAge==0||target<lastPacketAge){
   lastPose=Math.max(0,target-1);pose=target;
  }else{
   float predicted=pose+1;
   float error=target-predicted;
   pose=Math.min(Math.min(END,target+2),predicted+Math.max(-.25f,Math.min(.5f,error*.25f)));
  }
  lastPacketAge=target;
 }
 public float clipTime(float partial){
  float t=lastPose+(pose-lastPose)*Math.max(0,Math.min(1,partial));
  // Original clip strikes at 20, settles at 42. Keep recovery and the
  // counter window full length, compress only the lead-in and sweep.
  if(t<=IMPACT)return t*(20f/IMPACT);
  if(t<=IMPACT+3)return 20+(t-IMPACT)*(4f/3);
  if(t<OPEN_END)return 24+(t-IMPACT-3)*18f/(OPEN_END-IMPACT-3);
  return t-OPEN_END+42;
 }
 public float facing(){return dataManager.get(YAW);}
 public boolean open(){return age()>IMPACT&&age()<=OPEN_END;}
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
  return Servants.ownerOf(p)!=null || p==committed && DungeonRetaliation.legal(this,p) || p==getAttackTarget()&&!(p instanceof EntityRoyalHalberd)&&!(p instanceof EntityRoyalVanguard);
 }
 public boolean attackEntityFrom(DamageSource src,float amount){
  if(open()&&src.getTrueSource() instanceof EntityLivingBase&&!src.isDamageAbsolute())amount*=1.4f;
  return super.attackEntityFrom(src,amount);
 }
 private void reap(){
  double r=Math.toRadians(facing());
  if(style()!=0){
   for(EntityLivingBase p:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(4.5,1.5,4.5))){
    if(!eligible(p)||Math.abs(p.posY-posY)>1.5||!canEntityBeSeen(p))continue;
    double x=p.posX-posX,z=p.posZ-posZ;
    double front=z*Math.cos(r)-x*Math.sin(r),side=x*Math.cos(r)+z*Math.sin(r);
    if(style()==1){
     if(front<1.15||front>4.42||Math.abs(side)>.62)continue;
    }else if(Math.hypot(side,front-2.05)>1.18)continue;
    p.attackEntityFrom(DamageSource.causeMobDamage(this),(float)getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
   }
   return;
  }
  for(EntityLivingBase p:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(OUTER,1.5,OUTER))){
   if(!eligible(p)||Math.abs(p.posY-posY)>1.5)continue;
   double x=p.posX-posX,z=p.posZ-posZ,len=Math.hypot(x,z);
   if(len<INNER||len>OUTER||z*Math.cos(r)-x*Math.sin(r)<len*Math.cos(HALF_ARC)||!canEntityBeSeen(p))continue;
   p.attackEntityFrom(DamageSource.causeMobDamage(this),(float)getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
  }
 }
 private boolean stepBack(double angle){
  for(double delta:new double[]{0,.58,-.58}){
   double dx=Math.sin(angle+delta)*1.65,dz=-Math.cos(angle+delta)*1.65;
   BlockPos end=new BlockPos(posX+dx,posY-.15,posZ+dz);
   if(!world.getBlockState(end).isTopSolid()||!world.getCollisionBoxes(this,getEntityBoundingBox().expand(dx,0,dz)).isEmpty())continue;
   if(getNavigator().tryMoveToXYZ(posX+dx,posY,posZ+dz,1.3))return true;
  }
  return false;
 }
 protected void updateAITasks(){
  int t=age();
  EntityLivingBase p=getAttackTarget();
  if(t>0){
   if(owner()!=null&&!eligible(p)){dataManager.set(TIME,0);waitTicks=-1;return;}
   if(++t==IMPACT)reap();
   if(t==OPEN_END+1&&eligible(p))stepBack(Math.toRadians(facing()));
   if(t>END){getNavigator().clearPath();dataManager.set(TIME,0);waitTicks=4+rand.nextInt(9);return;}
   dataManager.set(TIME,t);return;
  }
  committed=null;
  p=DungeonRetaliation.prefer(this,p,p0->true);
  if(p!=getAttackTarget())setAttackTarget(p);
  if(!eligible(p)){if(p!=null)setAttackTarget(null);waitTicks=-1;return;}
  if(retreatTicks>0){retreatTicks--;return;}
  getLookHelper().setLookPositionWithEntity(p,30f,25f);
  double distance=getDistanceSq(p);
  double reach=turn%3==1?4.1:turn%3==2?2.95:3.32;
  if(distance>reach*reach||!canEntityBeSeen(p)||Math.abs(p.posY-posY)>1.5){
   if(ticksExisted%5==0)getNavigator().tryMoveToEntityLiving(p,1.15);return;
  }
  double a=Math.atan2(posX-p.posX,p.posZ-posZ);
  if(waitTicks==-1)waitTicks=rand.nextInt(12);
  if(waitTicks>0){waitTicks--;getNavigator().clearPath();return;}
  if(turn%3==0&&distance<INNER*INNER&&waitTicks==0&&stepBack(a)){waitTicks=-2;retreatTicks=8;return;}
  getNavigator().clearPath();
  committed=p;
  dataManager.set(STYLE,turn++%3);dataManager.set(YAW,(float)Math.toDegrees(a));dataManager.set(TIME,1);
 }
 public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound tag){
  super.readEntityFromNBT(tag);
  // 1.12 persists base attributes. Upgrade only previous defaults, not custom stats.
  net.minecraft.entity.ai.attributes.IAttributeInstance speed=getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
  net.minecraft.entity.ai.attributes.IAttributeInstance damage=getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE);
  if(speed.getBaseValue()==.253)speed.setBaseValue(.30);
  if(damage.getBaseValue()==6)damage.setBaseValue(10);
 }
 public void onUpdate(){
  super.onUpdate();
  if(world.isRemote)advancePose();
  if(age()>0)renderYawOffset=rotationYawHead=rotationYaw=facing();
 }
}
