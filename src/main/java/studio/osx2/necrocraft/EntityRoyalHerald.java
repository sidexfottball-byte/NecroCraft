package studio.osx2.necrocraft;
import net.minecraft.world.*;
import net.minecraft.entity.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.network.datasync.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import java.util.UUID;

@SummonableMob(id="royal_herald",mana=50,slots=1,level=1)
public final class EntityRoyalHerald extends EntityMob {
 private static final String GATE="NecroCraftGate",OWNER="necrocraft.owner",LIMIT="HeraldLimit",MINION="HeraldMinion",TURN="HeraldTurn";
 private static final DataParameter<Integer> TIME=EntityDataManager.createKey(EntityRoyalHerald.class,DataSerializers.VARINT);
 private static final DataParameter<Boolean> VEIL=EntityDataManager.createKey(EntityRoyalHerald.class,DataSerializers.BOOLEAN);
 private static final DataParameter<Integer> BOLT=EntityDataManager.createKey(EntityRoyalHerald.class,DataSerializers.VARINT);
 private static final DataParameter<Float> AX=EntityDataManager.createKey(EntityRoyalHerald.class,DataSerializers.FLOAT);
 private static final DataParameter<Float> AZ=EntityDataManager.createKey(EntityRoyalHerald.class,DataSerializers.FLOAT);
 private int shotWait=52,navWait;
 public int shot(){return dataManager.get(BOLT);}
 public float dx(){return dataManager.get(AX);}
 public float dz(){return dataManager.get(AZ);}
 private boolean mine(EntityLiving e){
  return e!=null&&e.getEntityData().getInteger(GATE)==getEntityData().getInteger(GATE)&&e.isEntityAlive()&&e.world==world&&getUniqueID().equals(e.getEntityData().getUniqueId("RoyalHerald"))&&Servants.ownerOf(e)==null;
 }
 private boolean covered(EntityLivingBase p){
  double x=posX-p.posX,z=posZ-p.posZ,d=Math.hypot(x,z);
  if(d<5)return false;
  for(EntityLiving e:tracked)if(mine(e)){
   double a=e.posX-p.posX,b=e.posZ-p.posZ,u=(a*x+b*z)/d;
   if(u>.3&&u<d-1&&Math.abs(a*z-b*x)<1.25*d)return true;
  }
  return false;
 }
 private boolean route(EntityLivingBase p,double x,double z){
  int[] room=GateRules.rooms(5)[3];
  double cx=GateDungeon.at(getEntityData().getInteger(GATE),0,65,room[0]).getX();
  BlockPos q=new BlockPos(x,65,z);
  if(Math.abs(x-cx)>room[2]-2||z<room[0]+2||z>room[1]-2||!world.isBlockLoaded(q)||!world.getBlockState(q.down()).isTopSolid())return false;
  if(!world.getCollisionBoxes(this,getEntityBoundingBox().offset(q.getX()+.5-posX,65-posY,q.getZ()+.5-posZ)).isEmpty())return false;
  net.minecraft.pathfinding.Path path=getNavigator().getPathToPos(q);
  if(path==null||path.getCurrentPathLength()==0)return false;
  double old=Math.hypot(posX-p.posX,posZ-p.posZ);
  for(int j=0;j<path.getCurrentPathLength();j++){
   net.minecraft.pathfinding.PathPoint n=path.getPathPointFromIndex(j);
   if(Math.hypot(n.x+.5-p.posX,n.z+.5-p.posZ)<Math.min(5,old-.45)||Math.abs(n.x-cx)>room[2]-1||n.z<room[0]+1||n.z>room[1]-1)return false;
  }
  return getNavigator().setPath(path,1.08);
 }
 private void relocate(EntityLivingBase p){
  if(covered(p)){getNavigator().clearPath();return;}
  if(--navWait>0)return;
  navWait=8;
  double d=Math.hypot(posX-p.posX,posZ-p.posZ);
  double turn=0;
  for(EntityLiving e:tracked)if(mine(e)){
   double x=e.posX-p.posX,z=e.posZ-p.posZ,r=Math.hypot(x,z);
   if(r<.25)continue;
   double reach=Math.max(Math.max(r+2.6,7),Math.min(15,d));
   if(route(p,p.posX+x*reach/r,p.posZ+z*reach/r))return;
   turn=((posX-p.posX)*z-(posZ-p.posZ)*x>=0?1:-1);
  }
  getNavigator().clearPath();
  double a=Math.atan2(posZ-p.posZ,posX-p.posX);
  if(turn!=0){
   double r=Math.max(7,Math.min(11,d));
   for(double da:new double[]{.79,.44,-.79})
    if(route(p,p.posX+r*Math.cos(a+turn*da),p.posZ+r*Math.sin(a+turn*da)))return;
  }
  if(d>=9)return;
  for(double dist:new double[]{5,2.4})for(double angle:new double[]{0,.53,-.53,1.05,-1.05,1.56,-1.56})
   if(route(p,posX+dist*Math.cos(a+angle),posZ+dist*Math.sin(a+angle)))return;
 }
 private void fire(EntityLivingBase p){
  double x=dx(),z=dz(),len=Math.hypot(x,z);
  if(len<.1||!validPlayer(p)||isOnSameTeam(p)||!canEntityBeSeen(p))return;
  double a=p.posX-posX,b=p.posZ-posZ,u=(a*x+b*z)/len;
  if(u>=4&&u<=len+.5&&Math.abs(a*z-b*x)<=.88*len&&Math.abs(p.posY-posY)<2.1)
   p.attackEntityFrom(DamageSource.causeIndirectMagicDamage(this,this),4f);
 }
 private void tactical(EntityLivingBase p){
  if(ticksExisted%10==0)for(int k=0;k<tracked.length;k++)
   if(tracked[k]==null&&getEntityData().hasUniqueId(MINION+k)){
    Entity cached=((WorldServer)world).getEntityFromUuid(getEntityData().getUniqueId(MINION+k));
    if(cached instanceof EntityLiving)tracked[k]=(EntityLiving)cached;
   }
  int s=shot();
  if(s>0){
   if(getDistanceSq(p)<16){dataManager.set(BOLT,0);shotWait=24;relocate(p);return;}
   if(s==18)fire(p);
   if(++s>24){s=0;shotWait=64;}
   dataManager.set(BOLT,s);return;
  }
  relocate(p);
  if(shotWait>0)shotWait--;
  if(shotWait>0||age()!=0||cooldown<=25||!covered(p)||!canEntityBeSeen(p)||getDistanceSq(p)>18*18)return;
  dataManager.set(AX,(float)(p.posX-posX));dataManager.set(AZ,(float)(p.posZ-posZ));dataManager.set(BOLT,1);
 }

 private int cooldown=30,reveal=0;
 private final EntityLiving[] tracked=new EntityLiving[3];
 public static void register(Object mod){
  EntityRegistry.registerModEntity(new ResourceLocation("necrocraft","royal_herald"),EntityRoyalHerald.class,"royal_herald",112,mod,80,2,true);
 }
 public static EntityRoyalHerald create(World w){return new EntityRoyalHerald(w);}
 static EntityLiving slot(World w,int rank,GateData.Gate gate,boolean boss,int index,int count){
  if(!boss&&rank==5&&gate.royal()&&!gate.private_()&&gate.stage==3&&gate.rooms().length>4){
   if(index!=0)return EntityRoyalVanguard.create(w);
   EntityRoyalHerald h=create(w);
   h.getEntityData().setInteger(LIMIT,Math.min(3,Math.max(1,count-1)));
   return h;
  }
  return EntityRoyalHalberd.slot(w,rank,gate,boss);
 }
 static void arrival(WorldServer w,EnumParticleTypes type,double x,double y,double z,int count,double a,double b,double c,double d,int[] args,EntityLiving mob){
  if(!(mob instanceof EntityRoyalHerald))EntityRoyalHalberd.arrival(w,type,x,y,z,count,a,b,c,d,args,mob);
 }
 public EntityRoyalHerald(World w){super(w);setSize(.72f,2.1f);experienceValue=10;}
 protected void entityInit(){
  super.entityInit();dataManager.register(AX,0f);dataManager.register(AZ,0f);dataManager.register(BOLT,0);dataManager.register(TIME,0);dataManager.register(VEIL,false);
 }
 protected void applyEntityAttributes(){
  super.applyEntityAttributes();
  getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(38);
  getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.25);
  getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(0);
  getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(2);
  getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(60);
  getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
 }
 protected void initEntityAI(){}
 public int age(){return dataManager.get(TIME);}
 public boolean hidden(){return dataManager.get(VEIL);}
 public boolean attackEntityAsMob(Entity e){return false;}
 public boolean attackEntityFrom(DamageSource src,float amount){
  boolean hit=super.attackEntityFrom(src,amount);
  if(hit&&!world.isRemote){reveal=64; dataManager.set(VEIL,false);}
  return hit;
 }
 private boolean hostile(){
  NBTTagCompound n=getEntityData();
  return !n.hasUniqueId(OWNER)&&Servants.ownerOf(this)==null&&n.hasKey(GATE,3)&&n.hasKey(LIMIT,3);
 }
 private int reserve(){
  NBTTagCompound n=getEntityData();
  int limit=Math.min(3,n.getInteger(LIMIT));
  for(int i=0;i<limit;i++){
   String key=MINION+i;
   if(!n.hasUniqueId(key))return i;
   EntityLiving e=tracked[i];
   if(e==null){
    Entity live=((WorldServer)world).getEntityFromUuid(n.getUniqueId(key));
    if(live instanceof EntityLiving)e=tracked[i]=(EntityLiving)live;
   }
   // A missing UUID may be an unloaded chunk. Do not copy its knight.
   if(e!=null&&!e.isEntityAlive()){
    tracked[i]=null;n.removeTag(key+"Most");n.removeTag(key+"Least");return i;
   }
  }
  return -1;
 }
 private boolean validPlayer(Entity p){
  if(!(p instanceof EntityPlayer)||isOnSameTeam(p)||p.world!=world||!p.isEntityAlive()||((EntityPlayer)p).isSpectator()||((EntityPlayer)p).isCreative())return false;
  int[] room=GateRules.rooms(5)[3];
  BlockPos center=GateDungeon.at(getEntityData().getInteger(GATE),0,65,room[0]);
  return p.posZ>=room[0]&&p.posZ<=room[1]+1&&Math.abs(p.posX-center.getX())<=room[2]+1&&Math.abs(p.posY-65)<16;
 }
 private void summon(EntityLivingBase target){
  if(!hostile()||!validPlayer(target)||!isEntityAlive())return;
  int i=reserve();if(i<0)return;
  NBTTagCompound n=getEntityData();
  int gate=n.getInteger(GATE),turn=n.getInteger(TURN);
  int[] room=GateRules.rooms(5)[3];
  BlockPos center=GateDungeon.at(gate,0,65,room[0]);
  EntityLiving body=turn%3==2?EntityRoyalHalberd.create(world):EntityRoyalVanguard.create(world);
  double a=rand.nextDouble()*Math.PI*2;
  for(int j=0;j<40;j++){
   double r=2.2+j/10;
   BlockPos q=new BlockPos(posX+r*Math.cos(a+j*2.4),65,posZ+r*Math.sin(a+j*2.4));
   if(q.getZ()<=room[0]+1||q.getZ()>=room[1]-1||Math.abs(q.getX()-center.getX())>=room[2]-1||!world.isBlockLoaded(q)||!world.getBlockState(q.down()).isTopSolid())continue;
   body.setLocationAndAngles(q.getX()+.5,65,q.getZ()+.5,rotationYaw,0);
   if(!world.getCollisionBoxes(body,body.getEntityBoundingBox()).isEmpty()||!world.checkNoEntityCollision(body.getEntityBoundingBox())||!body.canEntityBeSeen(this))continue;
   body.getEntityData().setInteger(GATE,gate);body.getEntityData().setUniqueId("RoyalHerald",getUniqueID());
   body.enablePersistence();
   if(world.spawnEntity(body)){
    body.setAttackTarget(target);tracked[i]=body;n.setUniqueId(MINION+i,body.getUniqueID());n.setInteger(TURN,turn+1);
    return;
   }
  }
 }
 private void aid(){
  UUID id=Servants.ownerOf(this);
  if(id==null)return;
  EntityPlayer p=world.getPlayerEntityByUUID(id);
  if(p==null||!p.isEntityAlive()||getDistanceSq(p)>12*12||!canEntityBeSeen(p))return;
  getLookHelper().setLookPositionWithEntity(p,24f,24f);
  if(age()==26&&p.getAbsorptionAmount()<3)p.setAbsorptionAmount(3);
 }
 protected void updateAITasks(){
  if(!isEntityAlive()||world.isRemote)return;
  boolean enemy=hostile();
  if(reveal>0)reveal--;
  EntityLivingBase focus=getAttackTarget();
  if(enemy&&(!validPlayer(focus)||ticksExisted%8==0)){
   focus=null;
   for(EntityPlayer p:world.playerEntities)if(validPlayer(p)&&(focus==null||getDistanceSq(p)<getDistanceSq(focus)))focus=p;
   setAttackTarget(focus);
  }
  if(enemy&&focus!=null)tactical(focus);
  else {if(shot()!=0)dataManager.set(BOLT,0);if(enemy)getNavigator().clearPath();}
  if(enemy&&focus!=null)getLookHelper().setLookPositionWithEntity(focus,30f,25f);
  if(!enemy&&Servants.ownerOf(this)==null){dataManager.set(VEIL,false);dataManager.set(TIME,0);return;}
  if(enemy&&focus==null){dataManager.set(VEIL,false);dataManager.set(TIME,0);return;}
  int t=age();
  if(t>0){
   if(t==26){if(enemy)summon(focus);else aid();}
   if(++t>44){t=0;cooldown=enemy?85+rand.nextInt(20):100;}
  }else if(--cooldown<=0){
   if(!enemy||reserve()>=0)t=1;
   else{cooldown=30;reveal=Math.max(reveal,12);}
  }
  dataManager.set(TIME,t);
  dataManager.set(VEIL,enemy&&shot()==0&&t==0&&reveal==0&&getDistanceSq(focus)>3.2*3.2);
 }
}
