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
 private EntityLivingBase committed;
 public int shot(){return dataManager.get(BOLT);}
 public float dx(){return dataManager.get(AX);}
 public float dz(){return dataManager.get(AZ);}
 private boolean mine(EntityLiving e){
  return e!=null&&e.getEntityData().getInteger(GATE)==getEntityData().getInteger(GATE)&&e.isEntityAlive()&&e.world==world&&getUniqueID().equals(e.getEntityData().getUniqueId("RoyalHerald"))&&Servants.ownerOf(e)==null;
 }
 private boolean covered(EntityLivingBase p){
  double x=posX-p.posX,z=posZ-p.posZ,d=Math.hypot(x,z);
  if(d<7)return false;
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
  if(len<.1||!validFocus(p)||isOnSameTeam(p)||!canEntityBeSeen(p))return;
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
   if(committed==null || !validFocus(committed)){dataManager.set(BOLT,0);shotWait=24;return;}
   p=committed;
   if(getDistanceSq(p)<16){dataManager.set(BOLT,0);shotWait=24;relocate(p);return;}
   if(s==18)fire(p);
   if(++s>24){s=0;shotWait=64;}
   dataManager.set(BOLT,s);return;
  }
  relocate(p);
  if(shotWait>0)shotWait--;
  if(shotWait>0||age()!=0||cooldown<=25||!covered(p)||!canEntityBeSeen(p)||getDistanceSq(p)>18*18)return;
  committed=p;
  dataManager.set(AX,(float)(p.posX-posX));dataManager.set(AZ,(float)(p.posZ-posZ));dataManager.set(BOLT,1);
 }

 private int cooldown=30;
 private final EntityLiving[] tracked=new EntityLiving[3];
 public static void register(Object mod){
  EntityRegistry.registerModEntity(new ResourceLocation("necrocraft","royal_herald"),EntityRoyalHerald.class,"royal_herald",112,mod,80,1,true);
 }
 public static EntityRoyalHerald create(World w){return new EntityRoyalHerald(w);}
 static EntityLiving slot(World w,int rank,GateData.Gate gate,boolean boss,int index,int count){
  if(!boss&&rank==5&&gate.royal()&&!gate.private_()&&gate.stage==3&&gate.rooms().length>4){
   if(index!=0)return EntityRoyalVanguard.create(w);
   EntityRoyalHerald h=create(w);
   h.getEntityData().setInteger(LIMIT,Math.min(3,Math.max(1,count-1)));
   h.dataManager.set(VEIL,true);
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
 public void readEntityFromNBT(NBTTagCompound n){
  super.readEntityFromNBT(n);
  dataManager.set(VEIL,hostile());
 }
 // Per-entity client clocks bridge skipped metadata packets without replaying poses.
 private static final class Clock {
  float before,now;
  void sample(int tick){
   if(tick==0){before=now=0;return;}
   before=now==0||tick+2<now?tick:now;
   now=Math.max(before,Math.min(tick+2,before+Math.max(.5f,Math.min(1.5f,tick+1-before))));
  }
  float at(float partial){return before+(now-before)*partial;}
 }
 private final Clock castClock=new Clock(),boltClock=new Clock();
 private float oldBody,body,oldLook,look;
 public float castTime(float pt){return castClock.at(pt);}
 public float boltTime(float pt){return boltClock.at(pt);}
 public float bodyYaw(float pt){return oldBody+(body-oldBody)*pt;}
 public float gaze(float pt){return oldLook+(look-oldLook)*pt;}
 public void onUpdate(){
  super.onUpdate();
  if(!world.isRemote)return;
  castClock.sample(age());boltClock.sample(shot());
  if(ticksExisted<=1)body=renderYawOffset;
  oldBody=body;oldLook=look;
  float delta=net.minecraft.util.math.MathHelper.wrapDegrees(renderYawOffset-body);
  body+=Math.max(-18f,Math.min(18f,delta*.38f));
  float aim=net.minecraft.util.math.MathHelper.wrapDegrees(rotationYawHead-body);
  look+=.35f*(Math.max(-52f,Math.min(52f,aim))-look);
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
 private boolean validFocus(EntityLivingBase p){
  return validPlayer(p) || p!=null && !(p instanceof EntityPlayer) && DungeonRetaliation.legal(this,p);
 }
 private void summon(EntityLivingBase target){
  if(!hostile()||!validFocus(target)||!isEntityAlive())return;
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
 // These are temporary combat escorts, not independent entries in the player's army.
 private static final String LINK="RoyalEscortSource";
 private final EntityLiving[] escorts=new EntityLiving[2];
 static boolean isEscort(Entity e){
  return (e instanceof EntityRoyalVanguard||e instanceof EntityRoyalHalberd)&&e.getEntityData().hasUniqueId(LINK);
 }
 private EntityPlayer master(){
  UUID id=Servants.ownerOf(this);
  EntityPlayer p=id==null?null:world.getPlayerEntityByUUID(id);
  return p!=null&&p.world==world&&p.isEntityAlive()&&!p.isSpectator()&&getDistanceSq(p)<=24*24?p:null;
 }
 private boolean combat(EntityPlayer p){
  EntityLivingBase t=getAttackTarget();
  return p!=null&&(PetOrders.takesCombatOrders(this)||PetOrders.order(this)==PetOrders.GUARD)
   &&ServantAi.isAttackable(t)&&!(t instanceof EntityMercenary)&&!p.isOnSameTeam(t)&&!isOnSameTeam(t)
   &&t.world==world&&getDistanceSq(t)<=24*24&&p.getDistanceSq(t)<=24*24
   &&((WorldServer)world).getEntityFromUuid(t.getUniqueID())==t;
 }
 static boolean linked(EntityLiving knight){
  Entity src=((WorldServer)knight.world).getEntityFromUuid(knight.getEntityData().getUniqueId(LINK));
  if(!(src instanceof EntityRoyalHerald)||!src.isEntityAlive())return false;
  EntityRoyalHerald h=(EntityRoyalHerald)src;
  EntityPlayer p=h.master();
  if(p==null||!p.getUniqueID().equals(Servants.ownerOf(knight))||knight.ticksExisted>=360||
      knight.getDistanceSq(p)>24*24||knight.getDistanceSq(h)>24*24)return false;
  // Never authorize an NBT copy after reload, even one with the same UUID.
  for(EntityLiving e:h.escorts)if(e==knight)return true;
  return false;
 }
 static void commandEscort(EntityLiving knight){
  if(!linked(knight)){knight.setDead();return;}
  EntityRoyalHerald h=(EntityRoyalHerald)((WorldServer)knight.world).getEntityFromUuid(knight.getEntityData().getUniqueId(LINK));
  EntityLivingBase target=h.combat(h.master())?h.getAttackTarget():null;
  if(knight.getAttackTarget()!=target){
   knight.getNavigator().clearPath();
   knight.setAttackTarget(target);
  }
 }
 public void setDead(){
  if(escorts!=null)for(EntityLiving e:escorts)if(e!=null&&!e.isDead)e.setDead();
  super.setDead();
 }
 private int vacant(){
  for(int i=0;i<escorts.length;i++){
   EntityLiving e=escorts[i];
   if(e==null||!e.isEntityAlive()||((WorldServer)world).getEntityFromUuid(e.getUniqueID())!=e)return i;
  }
  return -1;
 }
 private void reinforce(){
  EntityPlayer p=master();
  int i=vacant();
  if(i<0||!combat(p))return;
  EntityLivingBase target=getAttackTarget();
  int turn=getEntityData().getInteger(TURN);
  EntityLiving e=turn%3==2?EntityRoyalHalberd.create(world):EntityRoyalVanguard.create(world);
  double a=Math.atan2(target.posZ-posZ,target.posX-posX);
  WorldServer w=(WorldServer)world;
  for(int j=0;j<12;j++){
   double angle=a+2.4*j,r=2.2+j/6;
   for(int dy:new int[]{0,1,-1}){
    BlockPos q=new BlockPos(posX+r*Math.cos(angle),posY+dy,posZ+r*Math.sin(angle));
    if(!w.isBlockLoaded(q)||!ServantAi.safeGround(w,q))continue;
    e.setLocationAndAngles(q.getX()+.5,q.getY(),q.getZ()+.5,rotationYaw,0);
    if(!Servants.hasRoom(e,w,e.getEntityBoundingBox())||!e.canEntityBeSeen(this)||e.getDistanceSq(p)>24*24)continue;
    e.getEntityData().setUniqueId(OWNER,p.getUniqueID());
    e.getEntityData().setUniqueId(LINK,getUniqueID());
    escorts[i]=e;
    if(w.spawnEntity(e)){
     e.setAttackTarget(target);
     getEntityData().setInteger(TURN,turn+1);
    }else escorts[i]=null;
    return;
   }
  }
 }
 private boolean needsCast(){
  EntityPlayer p=master();
  return p!=null&&((vacant()>=0&&combat(p))||(getDistanceSq(p)<=144&&p.getAbsorptionAmount()<3&&canEntityBeSeen(p)));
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
  dataManager.set(VEIL,enemy);
  EntityLivingBase focus=getAttackTarget();
  if(enemy){
   if(age()>0||shot()>0) {
    focus=validFocus(committed)?committed:null;
   } else if(!validPlayer(focus)||ticksExisted%8==0) {
    EntityLivingBase fallback=null;
    for(EntityPlayer p:world.playerEntities)if(validPlayer(p)&&(fallback==null||getDistanceSq(p)<getDistanceSq(fallback)))fallback=p;
    focus=DungeonRetaliation.prefer(this,fallback,p->!(p instanceof EntityPlayer) || validPlayer(p));
    if(getAttackTarget()!=focus)setAttackTarget(focus);
   }
  }
  if(enemy&&focus!=null)tactical(focus);
  else {if(shot()!=0)dataManager.set(BOLT,0);if(enemy)getNavigator().clearPath();}
  if(enemy&&focus!=null)getLookHelper().setLookPositionWithEntity(focus,30f,25f);
  if(!enemy&&Servants.ownerOf(this)==null){dataManager.set(VEIL,false);dataManager.set(TIME,0);return;}
  if(enemy&&focus==null){dataManager.set(TIME,0);return;}
  int t=age();
  if(t>0){
   if(t==26){if(enemy)summon(focus);else {reinforce();aid();}}
   if(++t>44){t=0;cooldown=enemy?85+rand.nextInt(20):100;}
  }else if(--cooldown<=0){
   if(enemy?reserve()>=0:needsCast()){t=1;if(enemy)committed=focus;}
   else cooldown=enemy?30:5;
  }
  dataManager.set(TIME,t);
 }
}
