package studio.osx2.necrocraft;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import java.util.List;
import java.util.UUID;

public final class EntityCrimsonExecutioner extends EntityMob {
    private static final DataParameter<Integer> CLIP=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.VARINT);
    private static final DataParameter<Integer> START=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.VARINT);
    private static final DataParameter<Boolean> MIRROR=EntityDataManager.createKey(EntityCrimsonExecutioner.class,DataSerializers.BOOLEAN);
    private final BossInfoServer bar=new BossInfoServer(new TextComponentTranslation("entity.necrocraft.crimson_executioner.name"),
            BossInfo.Color.RED,BossInfo.Overlay.PROGRESS);
    private BlockPos lower,upper,home;
    private EntityLivingBase prey;
    private UUID lastVictim;
    private int rest=16,attackIndex;
    private float strikeYaw;
    private boolean landed;

    public EntityCrimsonExecutioner(World world){super(world);setSize(2.25F,1.70F);experienceValue=35;stepHeight=1.0F;}
    @Override protected void entityInit(){super.entityInit();dataManager.register(CLIP,0);dataManager.register(START,0);dataManager.register(MIRROR,false);}
    @Override protected void initEntityAI(){}
    @Override protected void applyEntityAttributes(){
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(96);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(.31);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(3);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(.9);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(8);
    }
    @Override public EnumCreatureAttribute getCreatureAttribute(){return EnumCreatureAttribute.ARTHROPOD;}
    @Override protected boolean canDespawn(){return lower==null&&super.canDespawn();}
    @Override public void setInWeb(){}
    @Override protected net.minecraft.util.SoundEvent getAmbientSound(){return SoundEvents.ENTITY_SPIDER_AMBIENT;}
    @Override protected net.minecraft.util.SoundEvent getHurtSound(DamageSource source){return SoundEvents.ENTITY_SPIDER_HURT;}
    @Override protected net.minecraft.util.SoundEvent getDeathSound(){return SoundEvents.ENTITY_SPIDER_DEATH;}
    @Override public void addTrackingPlayer(EntityPlayerMP player){super.addTrackingPlayer(player);if(area().contains(player.getPositionVector()))bar.addPlayer(player);}
    @Override public void removeTrackingPlayer(EntityPlayerMP player){super.removeTrackingPlayer(player);bar.removePlayer(player);}
    public int phase(){return dataManager.get(CLIP);}
    public int phaseAge(){return Math.max(0,(int)world.getTotalWorldTime()-dataManager.get(START));}
    public boolean mirrored(){return dataManager.get(MIRROR);}
    public boolean exposed(){return ExecutionerMotion.exposed(phase(),phaseAge());}
    public boolean stage(BlockPos feet,AxisAlignedBB area,float yaw){
        lower=new BlockPos(area.minX+1,area.minY,area.minZ+1);
        upper=new BlockPos(area.maxX-2,area.maxY-1,area.maxZ-2);
        home=feet;
        setLocationAndAngles(feet.getX()+.5,feet.getY(),feet.getZ()+.5,yaw,0);
        if(!world.getCollisionBoxes(this,getEntityBoundingBox()).isEmpty())return false;
        enablePersistence();
        return true;
    }
    private AxisAlignedBB area(){return lower==null?getEntityBoundingBox().grow(28,8,28):new AxisAlignedBB(lower,upper.add(1,1,1));}
    private boolean foe(EntityLivingBase e){return e!=null&&e!=this&&SpiderCombat.targetable(e)&&area().contains(e.getPositionVector());}
    private EntityLivingBase choose(){
        List<EntityLivingBase> targets=world.getEntitiesWithinAABB(EntityLivingBase.class,area(),this::foe);
        EntityLivingBase result=null;double best=Double.POSITIVE_INFINITY;
        for(EntityLivingBase t:targets){
            double d=getDistanceSq(t)*(t.getUniqueID().equals(lastVictim)&&targets.size()>1?2.5:1);
            if(d<best){best=d;result=t;}
        }
        return result;
    }
    private void enter(int clip){
        dataManager.set(START,(int)world.getTotalWorldTime());dataManager.set(CLIP,clip);landed=false;
        if(clip!=0){getNavigator().clearPath();strikeYaw=rotationYaw;dataManager.set(MIRROR,(attackIndex&1)!=0);}
    }
    @Override public boolean attackEntityFrom(DamageSource source,float amount){
        if(source==DamageSource.IN_WALL||source==DamageSource.FALL)return false;
        // The damaged shell opens in recovery, but normal attacks still do chip damage.
        if(!exposed()&&source!=DamageSource.OUT_OF_WORLD&&!source.isCreativePlayer()&&!source.isUnblockable())amount*=.48F;
        return super.attackEntityFrom(source,amount);
    }
    @Override public void onUpdate(){
        super.onUpdate();
        if(world.isRemote||!isEntityAlive())return;
        bar.setPercent(getHealth()/getMaxHealth());
        if(ticksExisted%10==0)for(net.minecraft.entity.player.EntityPlayer player:world.playerEntities)
            if(player instanceof EntityPlayerMP){
                if(!player.isSpectator()&&area().contains(player.getPositionVector()))bar.addPlayer((EntityPlayerMP)player);
                else bar.removePlayer((EntityPlayerMP)player);
            }
        int clip=phase(),age=phaseAge();
        if(clip==ExecutionerMotion.IDLE){
            if(rest>0)rest--;
            if(!foe(prey)||ticksExisted%16==0)prey=choose();
            if(!foe(prey)){
                if(home!=null&&getDistanceSq(home.getX()+.5,home.getY(),home.getZ()+.5)>10){
                    if(ticksExisted%12==0||getNavigator().noPath())
                        getNavigator().tryMoveToXYZ(home.getX()+.5,home.getY(),home.getZ()+.5,.8);
                }else getNavigator().clearPath();
                return;
            }
            double d=Math.hypot(prey.posX-posX,prey.posZ-posZ);
            float desired=SpiderAim.yaw(posX,posZ,prey.getPositionVector());
            float angle=Math.abs(MathHelper.wrapDegrees(desired-rotationYaw));
            if(rest<=0&&d<=4.15&&Math.abs(prey.posY-posY)<2.1&&canEntityBeSeen(prey)){
                int next=angle>90?ExecutionerMotion.SWEEP:
                        new int[]{ExecutionerMotion.EXECUTION,ExecutionerMotion.FEINT,ExecutionerMotion.CLAMP,ExecutionerMotion.EXECUTION}[attackIndex%4];
                attackIndex++;lastVictim=prey.getUniqueID();enter(next);
                playSound(SoundEvents.BLOCK_STONE_PLACE,1.15F,.53F);
            }else if(ticksExisted%8==0||getNavigator().noPath()){
                double speed=d>6?1.25:1.0;
                if(!getNavigator().tryMoveToEntityLiving(prey,speed)){
                    // Large body cannot follow a player into a tiny corner. Approach
                    // the reachable sides of that corner instead of idling forever.
                    for(int[] offset:new int[][]{{2,0},{-2,0},{0,2},{0,-2}})
                        if(getNavigator().tryMoveToXYZ(prey.posX+offset[0],prey.posY,prey.posZ+offset[1],speed))break;
                }
            }
            return;
        }
        getNavigator().clearPath();setAIMoveSpeed(0);motionX*=.25;motionZ*=.25;
        if(clip!=ExecutionerMotion.SWEEP&&age<=8&&foe(prey))
            strikeYaw=SpiderAim.turn(strikeYaw,SpiderAim.yaw(posX,posZ,prey.getPositionVector()),8);
        float yaw=strikeYaw+(float)ExecutionerMotion.spin(clip,age);
        rotationYaw=rotationYawHead=renderYawOffset=yaw;
        if(age>=8&&age<ExecutionerMotion.HIT[clip]&&age%4==0)telegraph(clip);
        if(!landed&&age>=ExecutionerMotion.HIT[clip]){
            landed=true;strike(clip);playSound(SoundEvents.ENTITY_IRONGOLEM_ATTACK,1.15F,.60F);
        }
        if(age>=ExecutionerMotion.DURATION[clip]){
            prey=null;rest=7;enter(ExecutionerMotion.IDLE);
        }
    }
    private void telegraph(int clip){
        if(!(world instanceof WorldServer))return;
        WorldServer w=(WorldServer)world;
        int n=clip==ExecutionerMotion.SWEEP?24:16;
        double span=clip==ExecutionerMotion.SWEEP?360:clip==ExecutionerMotion.CLAMP?128:82;
        double radius=clip==ExecutionerMotion.CLAMP?4.8:clip==ExecutionerMotion.SWEEP?4.05:4.45;
        for(int i=0;i<=n;i++){
            double a=Math.toRadians(strikeYaw-span*.5+span*i/n);
            w.spawnParticle(EnumParticleTypes.REDSTONE,posX-Math.sin(a)*radius,posY+.10,posZ+Math.cos(a)*radius,1,0D,0D,0D,0D);
            if(clip==ExecutionerMotion.CLAMP&&i%2==0)
                w.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY,posX-Math.sin(a)*1.8,posY+.10,posZ+Math.cos(a)*1.8,1,0D,0D,0D,0D);
        }
    }
    private void strike(int clip){
        Vec3d forward=Vec3d.fromPitchYaw(0,strikeYaw);
        for(EntityLivingBase t:world.getEntitiesWithinAABB(EntityLivingBase.class,getEntityBoundingBox().grow(5,2.2,5),this::foe)){
            double dx=t.posX-posX,dz=t.posZ-posZ;
            double f=dx*forward.x+dz*forward.z,s=dx*forward.z-dz*forward.x;
            if(mirrored()&&clip==ExecutionerMotion.FEINT)s=-s;
            if(!ExecutionerMotion.hits(clip,f,s,t.posY-posY)||!canEntityBeSeen(t))continue;
            float dmg=clip==ExecutionerMotion.CLAMP?9:clip==ExecutionerMotion.SWEEP?6:8;
            if(t.attackEntityFrom(DamageSource.causeMobDamage(this),dmg)){
                double d=Math.max(.25,Math.hypot(dx,dz));
                t.addVelocity(dx/d*.48,.12,dz/d*.48);t.velocityChanged=true;
            }
        }
        if(world instanceof WorldServer)((WorldServer)world).spawnParticle(EnumParticleTypes.BLOCK_DUST,
                posX+forward.x*2.4,posY+.14,posZ+forward.z*2.4,25,1,.1,1,.05,
                net.minecraft.block.Block.getStateId(world.getBlockState(new BlockPos(posX,posY-1,posZ))));
    }
    @Override public void writeEntityToNBT(NBTTagCompound n){
        super.writeEntityToNBT(n);
        if(lower!=null){n.setLong("RoomMin",lower.toLong());n.setLong("RoomMax",upper.toLong());n.setLong("Home",home.toLong());}
        n.setInteger("AttackIndex",attackIndex);
    }
    @Override public void readEntityFromNBT(NBTTagCompound n){
        super.readEntityFromNBT(n);
        if(n.hasKey("RoomMin")){lower=BlockPos.fromLong(n.getLong("RoomMin"));upper=BlockPos.fromLong(n.getLong("RoomMax"));home=BlockPos.fromLong(n.getLong("Home"));}
        attackIndex=n.getInteger("AttackIndex");enter(0);
    }
}
