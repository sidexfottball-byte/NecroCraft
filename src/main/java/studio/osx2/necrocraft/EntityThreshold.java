package studio.osx2.necrocraft;
import net.minecraft.world.World;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.*;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.*;
import net.minecraftforge.fml.common.registry.EntityRegistry;

public final class EntityThreshold extends EntityMob {
 public static void register(Object mod){
  EntityRegistry.registerModEntity(new ResourceLocation("necrocraft","threshold"),EntityThreshold.class,"threshold",109,mod,80,2,true);
 }
 private static final DataParameter<Integer> TIME=EntityDataManager.createKey(EntityThreshold.class,DataSerializers.VARINT);
 private static final DataParameter<Float> YAW=EntityDataManager.createKey(EntityThreshold.class,DataSerializers.FLOAT);
 public static final int IMPACT=21, CLOSE=50, END=57;
 public static final double LENGTH=6.5, WIDTH=1.05;
 private EntityLivingBase committed;
 private int waitTicks=14;
 public EntityThreshold(World world) {
  super(world); setSize(.99f,2.52f); experienceValue=5;
  setItemStackToSlot(EntityEquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
  setDropChance(EntityEquipmentSlot.HEAD,0);
 }
 protected void entityInit(){super.entityInit();dataManager.register(TIME,0);dataManager.register(YAW,0f);}
 protected void applyEntityAttributes(){
  super.applyEntityAttributes();
  getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(90);
  getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.25);
  getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3);
  getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(2);
  getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(35);
  getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
 }
 protected void initEntityAI(){
  tasks.addTask(0,new EntityAISwimming(this));
  targetTasks.addTask(1,new EntityAINearestAttackableTarget<EntityPlayer>(this,EntityPlayer.class,true));
 }
 public int age(){return dataManager.get(TIME);}
 public float facing(){return dataManager.get(YAW);}
 public boolean open(){return age()>IMPACT&&age()<=CLOSE;}
 public boolean attackEntityFrom(DamageSource src,float amount){
  if(src.getTrueSource() instanceof EntityLivingBase&&!src.isDamageAbsolute())amount*=open()?1.65f:.45f;
  return super.attackEntityFrom(src,amount);
 }
 private boolean eligible(EntityLivingBase p){
  if(p==null||!p.isEntityAlive()||p.world!=world)return false;
  return !(p instanceof EntityPlayer)||(!((EntityPlayer)p).isSpectator()&&!((EntityPlayer)p).isCreative());
 }
 private void slam(){
  double r=Math.toRadians(facing()),cx=Math.cos(r),sx=Math.sin(r);
  if(committed!=null && !(committed instanceof EntityPlayer) && DungeonRetaliation.legal(this,committed))
   slamAt(committed,cx,sx);
  for(EntityPlayer p:world.playerEntities) slamAt(p,cx,sx);
 }
 private void slamAt(EntityLivingBase p,double cx,double sx){
   if(!eligible(p)||Math.abs(p.posY-posY)>1.65||!canEntityBeSeen(p))return;
   double x=p.posX-posX,z=p.posZ-posZ,d=z*cx-x*sx;
   if(d>=-.25&&d<=LENGTH&&Math.abs(x*cx+z*sx)<=WIDTH)
    p.attackEntityFrom(DamageSource.causeMobDamage(this),(float)getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue());
 }
 protected void updateAITasks(){
  super.updateAITasks();
  int t=age();
  if(t>0){
   getNavigator().clearPath();
   if(++t==IMPACT)slam();
   if(t>END){t=0; waitTicks=12;}
   dataManager.set(TIME,t);
   return;
  }
  if(waitTicks>0)waitTicks--;
  EntityLivingBase p=DungeonRetaliation.prefer(this,getAttackTarget(),p0->true);
  if(p!=getAttackTarget())setAttackTarget(p);
  if(!eligible(p))return;
  getLookHelper().setLookPositionWithEntity(p,30f,25f);
  if(getDistanceSq(p)>31||!canEntityBeSeen(p)||Math.abs(p.posY-posY)>1.65){
   if(ticksExisted%5==0)getNavigator().tryMoveToEntityLiving(p,1.12);
   return;
  }
  getNavigator().clearPath();
  if(waitTicks==0){
   committed=p;
   dataManager.set(YAW,(float)Math.toDegrees(Math.atan2(posX-p.posX,p.posZ-posZ)));
   dataManager.set(TIME,1);
  }
 }
 public void onUpdate(){
  super.onUpdate();
  if(age()>0)renderYawOffset=rotationYawHead=rotationYaw=facing();
 }
}
