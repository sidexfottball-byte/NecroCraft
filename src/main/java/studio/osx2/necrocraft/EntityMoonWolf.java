package studio.osx2.necrocraft;
import net.minecraft.world.*;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.network.datasync.*;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import java.util.*;

public abstract class EntityMoonWolf extends EntityMob {
 public static void register(Object mod){
  EntityRegistry.registerModEntity(new ResourceLocation("necrocraft","trail_fang"),EntityTrailFang.class,"trail_fang",113,mod,96,1,true);
  EntityRegistry.registerModEntity(new ResourceLocation("necrocraft","bell_mane"),EntityBellMane.class,"bell_mane",114,mod,96,1,true);
  EntityRegistry.registerModEntity(new ResourceLocation("necrocraft","hollow_moon"),EntityHollowMoon.class,"hollow_moon",115,mod,96,1,true);
 }
 static boolean hunt(int rank,GateData.Gate g){return rank==1&&g.rank==1&&!g.trial&&!g.marshal&&!g.private_();}
 static EntityLiving slot(World w,int rank,GateData.Gate g,boolean boss,int i,int count){
  if(hunt(rank,g)){
   if(g.stage==1&&!boss&&g.waiting==0&&i==0)return new EntityBellMane(w);
   if(g.stage==1&&!boss||g.stage==2&&boss)return new EntityTrailFang(w);
  }
  return EntityRoyalHerald.slot(w,rank,g,boss,i,count);
 }
 static EntityLiving dungeonBoss(World w,int rank,GateData.Gate g){
  if(hunt(rank,g)&&g.stage==2){EntityHollowMoon.columns(w,g.id);return new EntityHollowMoon(w);}
  if(rank==0 && g.rank==0 && !g.private_()) return new EntityThreshold(w);
  return GateDungeon.boss(w,rank);
 }
 static void arrival(WorldServer w,EnumParticleTypes type,double x,double y,double z,int count,double a,double b,double c,double d,int[] args,EntityLiving m){
  if(!(m instanceof EntityMoonWolf))EntityRoyalHerald.arrival(w,type,x,y,z,count,a,b,c,d,args,m);
 }
 private static final DataParameter<Integer> TIME=EntityDataManager.createKey(EntityMoonWolf.class,DataSerializers.VARINT);
 private static final DataParameter<Float> YAW=f(),X1=f(),Z1=f(),X2=f(),Z2=f(),X3=f(),Z3=f();
 private static DataParameter<Float> f(){return EntityDataManager.createKey(EntityMoonWolf.class,DataSerializers.FLOAT);}
 private final double[] hx=new double[13],hz=new double[13];
 private int samples,waitTicks,leg,stalk;
 private EntityLivingBase locked;
 private final Set<UUID> touched=new HashSet<>();
 public EntityMoonWolf(World w){super(w);experienceValue=4;waitTicks=7+rand.nextInt(12);stalk=rand.nextInt(40);}
 protected void entityInit(){
  super.entityInit();dataManager.register(TIME,0);dataManager.register(YAW,0f);
  dataManager.register(X1,0f);dataManager.register(Z1,0f);dataManager.register(X2,0f);dataManager.register(Z2,0f);dataManager.register(X3,0f);dataManager.register(Z3,0f);
 }
 public int kind(){return 0;}
 protected void applyEntityAttributes(){
  super.applyEntityAttributes();
  int k=kind();
  getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(k==2?160:k==1?28:20);
  getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(k==2?.29:k==1?.24:.32);
  getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(k==2?6:k==1?4:3);
  getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(k==2?5:1);
  getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(68);
  getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(k==2?1:.15);
 }
 protected void initEntityAI(){
  tasks.addTask(0,new EntityAISwimming(this));
  targetTasks.addTask(1,new EntityAINearestAttackableTarget<EntityPlayer>(this,EntityPlayer.class,true));
 }
 public int age(){return dataManager.get(TIME);}
 public float facing(){return dataManager.get(YAW);}
 public float trailX(int i){return dataManager.get(i==0?X1:i==1?X2:X3);}
 public float trailZ(int i){return dataManager.get(i==0?Z1:i==1?Z2:Z3);}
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
  return Servants.ownerOf(p)!=null || p==locked && DungeonRetaliation.legal(this,p) || p==getAttackTarget()&&!(p instanceof EntityMoonWolf);
 }
 public boolean attackEntityAsMob(Entity e){return false;}
 private void hit(EntityLivingBase e){
  if(eligible(e)&&canEntityBeSeen(e)&&touched.add(e.getUniqueID()))e.attackEntityFrom(DamageSource.causeMobDamage(this),(float)getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
 }
 private void remember(EntityLivingBase p){
  if(locked!=p){samples=0;locked=p;}
  int k=samples++%13;hx[k]=p.posX;hz[k]=p.posZ;
 }
 private void begin(EntityLivingBase p){
  touched.clear();leg=0;
  int i=samples%13,j=(samples+6)%13;
  dataManager.set(X1,(float)hx[i]);dataManager.set(Z1,(float)hz[i]);
  dataManager.set(X2,(float)hx[j]);dataManager.set(Z2,(float)hz[j]);
  dataManager.set(X3,(float)p.posX);dataManager.set(Z3,(float)p.posZ);
  orient(p.posX,p.posZ);
  dataManager.set(TIME,1);
 }
 private void orient(double x,double z){dataManager.set(YAW,(float)Math.toDegrees(Math.atan2(posX-x,z-posZ)));}
 private void finish(){waitTicks=10+rand.nextInt(11);samples=0;locked=null;stalk=25+rand.nextInt(35);dataManager.set(TIME,0);}
 /** The pack does not stand in a line: each hound slips round to its own side of the prey before it springs. */
 private void circle(EntityLivingBase p){
  double a=Math.atan2(posZ-p.posZ,posX-p.posX)+((getEntityId()&1)==0?.7:-.7);
  double r=3.8+(getEntityId()%3)*.6;
  getNavigator().tryMoveToXYZ(p.posX+Math.cos(a)*r,p.posY,p.posZ+Math.sin(a)*r,1.2);
 }
 private int leap(int t){
  while(leg<3&&Math.hypot(trailX(leg)-posX,trailZ(leg)-posZ)<.16)leg++;
  if(leg>=3){if(eligible(locked)&&getDistanceSq(locked)<1.15)hit(locked);return 37;}
  double x=trailX(leg)-posX,z=trailZ(leg)-posZ,len=Math.hypot(x,z);
  orient(trailX(leg),trailZ(leg));
  double step=Math.min(.83,len);
  double ox=posX,oz=posZ;
  move(MoverType.SELF,step*x/len,0,step*z/len);
  if(eligible(locked)&&Math.abs(locked.posY-posY)<1.45&&getDistanceSq(locked)<1.24)hit(locked);
  return Math.hypot(posX-ox,posZ-oz)<.055?37:t;
 }
 public boolean attackEntityFrom(DamageSource src,float amount){
  if(kind()==2&&age()>=80&&age()<120&&src.getTrueSource() instanceof EntityLivingBase)amount*=1.6f;
  return super.attackEntityFrom(src,amount);
 }
 private int howl(int t){
  if(t>49)return t;
  double r=.8+(t-23)*.38;
  for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(11.9,2,11.9))){
   if(!eligible(e)||!canEntityBeSeen(e))continue;
   double d=Math.hypot(e.posX-posX,e.posZ-posZ);
   if(t<=22){
    if(d<=1.85&&Math.abs(e.posY-posY)<1.9)return 50;
   }else if(Math.abs(d-r)<=.45&&e.posY-posY<.48&&e.posY-posY>-.9)hit(e);
  }
  return t;
 }
 private int rush(int t){
  double a=Math.toRadians(facing()),dx=-Math.sin(a),dz=Math.cos(a);
  double ox=posX,oz=posZ;
  move(MoverType.SELF,dx*.92,0,dz*.92);
  for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(.32,.08,.32)))hit(e);
  if(Math.hypot(posX-ox,posZ-oz)<.86){
   AxisAlignedBB b=getEntityBoundingBox().offset(dx*.42,0,dz*.42);
   for(BlockPos q:BlockPos.getAllInBox(new BlockPos(b.minX,b.minY,b.minZ),new BlockPos(b.maxX,b.minY+1,b.maxZ)))
    if(world.getBlockState(q).getBlock()==EntityHollowMoon.COPPER)return 80;
   return 56;
  }
  return t;
 }
 private int pawCooldown;
 private boolean needsSignature;
 public int impact(){return kind()==0?6:kind()==1?9:15;}
 public int pawEnd(){return kind()==0?14:kind()==1?21:31;}
 public double pawReach(){return kind()==0?1.8:kind()==1?1.85:2.85;}
 private boolean inPaw(EntityLivingBase p,boolean checkFacing){
  if(!eligible(p)||!canEntityBeSeen(p)||Math.abs(p.posY-posY)>(kind()==2?1.4:1.04))return false;
  double x=p.posX-posX,z=p.posZ-posZ,d=Math.hypot(x,z);
  if(d>pawReach())return false;
  if(!checkFacing)return true;
  double a=Math.toRadians(facing());
  return z*Math.cos(a)-x*Math.sin(a)>=d*Math.cos(Math.toRadians(kind()==0?37:kind()==1?54:74));
 }
 private void swipe(){
  if(kind()!=2){
   if(inPaw(locked,true)){
    hit(locked);
    if(kind()==1&&locked.isEntityAlive()){
     double a=Math.toRadians(facing());
     locked.knockBack(this,.42f,Math.sin(a),-Math.cos(a));
    }
   }
  }else{
   for(EntityLivingBase e:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(3,1.5,3)))if(inPaw(e,true))hit(e);
  }
 }
 protected void updateAITasks(){
  if(pawCooldown>0)pawCooldown--;
  int t=age();
  if(t>0){
   if(owner()!=null&&getAttackTarget()!=locked){finish();return;}
   getNavigator().clearPath();motionX=motionZ=0;
   if(t>=131){
    int u=t-130+1;
    if(u==impact())swipe();
    if(u>pawEnd()){finish();return;}
    dataManager.set(TIME,130+u);return;
   }
   ++t;
   if(kind()==0){
    if(t>=17&&t<=36)t=leap(t);
    if(t>55){finish();return;}
   }else if(kind()==1){
    t=howl(t);
    if(t>64){finish();return;}
   }else{
    if(t>=29&&t<=55)t=rush(t);
    if(t==79||t>=120){finish();return;}
   }
   dataManager.set(TIME,t);return;
  }
  if(waitTicks>0)waitTicks--;
  // one of the pack has seen the prey: all of them have (the master of the hunt waits for his own hall)
  if(owner()==null&&getAttackTarget()!=null&&(ticksExisted+getEntityId())%20==0)
   for(EntityMoonWolf kin:world.getEntitiesWithinAABB(EntityMoonWolf.class,getEntityBoundingBox().grow(24,8,24)))
    if(kin!=this&&kin.kind()!=2&&kin.getAttackTarget()==null&&kin.owner()==null)kin.setAttackTarget(getAttackTarget());
  EntityLivingBase p=DungeonRetaliation.prefer(this,getAttackTarget(),p0->true);
  if(p!=getAttackTarget())setAttackTarget(p);
  if(!eligible(p)){if(p!=null)setAttackTarget(null);samples=0;return;}
  remember(p);
  getLookHelper().setLookPositionWithEntity(p,30,20);
  if(getDistanceSq(p)>(kind()==2?324:81)||!canEntityBeSeen(p)||Math.abs(p.posY-posY)>1.65){
   if(ticksExisted%5==0)getNavigator().tryMoveToEntityLiving(p,1.11);return;
  }
  if(kind()==0&&stalk>0)stalk--;
  if(kind()==0&&owner()==null&&(waitTicks>0||stalk>0)&&getDistanceSq(p)>9){if(ticksExisted%8==0)circle(p);}
  else getNavigator().clearPath();
  if(waitTicks==0&&samples>=5&&pawCooldown==0&&!needsSignature&&inPaw(p,false)){
   orient(p.posX,p.posZ);
   touched.clear();locked=p;
   needsSignature=true;pawCooldown=kind()==0?33:kind()==1?54:68;
   dataManager.set(TIME,131);return;
  }
  if(waitTicks==0&&stalk==0&&samples>=13){needsSignature=false;begin(p);}
 }
 // Per-entity samples, never stored on a renderer (which is shared by the whole pack).
 // Only the client uses these. Facing, collision and damage stay server-authoritative.
 private float lastBody,bodyYaw,lastLook,lookYaw;
 private int packetTime,previousTime,visualTime,cutFrom,blendTicks;
 private boolean sampled;

 public float visualYaw(float partial){
  return sampled?lastBody+(bodyYaw-lastBody)*partial:renderYawOffset;
 }
 public float visualLook(float partial){return lastLook+(lookYaw-lastLook)*partial;}
 public float visualAge(float partial){return previousTime+(visualTime-previousTime)*partial;}
 public int transitionFrom(){return cutFrom;}
 public float transitionWeight(float partial){return Math.max(0,(blendTicks-partial)/3f);}

 private void sampleVisuals(){
  int next=age();
  float target=next>0?facing():renderYawOffset;
  if(!sampled){bodyYaw=target;sampled=true;}
  lastBody=MathHelper.wrapDegrees(bodyYaw);
  // Follow the short arc across +/-180. Even a full reversal settles before the first paw impact.
  float limit=next>0?40f:24f;
  bodyYaw=lastBody+MathHelper.clamp(MathHelper.wrapDegrees(target-lastBody),-limit,limit);
  lastLook=lookYaw;
  float look=next>0?0:MathHelper.clamp(MathHelper.wrapDegrees(rotationYawHead-bodyYaw),-60f,60f);
  lookYaw+=MathHelper.clamp(look-lastLook,-18f,18f);

  // TIME is a state code as well as a clock. Never play through the unused ticks
  // on a howl interrupt, an early landing, a pillar crash or entry into a paw attack.
  previousTime=visualTime;
  boolean newClip=next==0||packetTime==0||(next>130)!=(packetTime>130);
  if(newClip||next<packetTime||next-packetTime>3){
   if(!newClip&&next-packetTime>3&&next<=120){
    cutFrom=visualTime;
    blendTicks=3;
   }else blendTicks=0;
   previousTime=next;
  }else if(blendTicks>0)blendTicks--;
  // In lockstep this is precisely TIME + partialTicks. Bridge one late packet,
  // then hold the last sample until the server catches up instead of replaying it.
  visualTime=next==0?0:Math.min(next+2,Math.max(next+1,previousTime+1));
  packetTime=next;
 }

 @Override public void onUpdate(){
  super.onUpdate();
  if(world.isRemote)sampleVisuals();
  else if(age()>0)renderYawOffset=rotationYawHead=rotationYaw=facing();
 }
}
